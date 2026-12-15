import { useMemo, useRef, useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { AxiosResponse } from 'axios';

import useAutosave from '../../../../hooks/useAutosave';
import testingActivitiesAPI from '../../../../api-service/consep/testingActivitiesAPI';
import { ActivityVersion, readActivityVersion } from '../../../../api-service/consep/activityVersion';
import {
  ActivityRecordType, ReplicateType, TestingTypes
} from '../../../../types/consep/TestingActivityType';
import useActivityConflict from './useActivityConflict';
import isEditConflict from './isEditConflict';
import { isDateRangeOrdered } from './dateRange';

type Snapshot = { activityRecord: ActivityRecordType; replicates: ReplicateType[] };

export type RunActivityMutation = <T>(
  mutation: (version: ActivityVersion) => Promise<AxiosResponse<T>>,
  reconcileReplicates?: (data: T, current: ReplicateType[]) => ReplicateType[]
) => Promise<T>;

const toDate = (value?: string) => (value ? new Date(value) : null);

const snapshotsEqual = (a: Snapshot, b: Snapshot) => (
  JSON.stringify({ ...a, activityRecord: { ...a.activityRecord, updateTimestamp: undefined } })
    === JSON.stringify({ ...b, activityRecord: { ...b.activityRecord, updateTimestamp: undefined } })
);

/**
 * Moisture/Purity auto save: the activity record and the replicates go out together in
 * one PUT, locked on the activity's updateTimestamp (#2782).
 */
const useTestAutosave = (
  testType: TestingTypes,
  riaKey: string | undefined,
  // False once the test is completed or accepted (#2784): nothing on the page saves.
  isEditable: boolean
) => {
  const [activityRecord, setActivityRecord] = useState<ActivityRecordType>();
  const [replicates, setReplicates] = useState<ReplicateType[]>([]);
  // Reported by ActivityResult when a replicate cell is invalid.
  const [isReplicatesBlocked, setReplicatesBlocked] = useState(false);
  const { isConflict, markConflict, clearConflict } = useActivityConflict();
  const conflictRef = useRef(false);
  const versionRef = useRef<ActivityVersion | undefined>(undefined);
  const mutationRunningRef = useRef(false);
  const [isActivityMutationRunning, setIsActivityMutationRunning] = useState(false);

  const recordConflict = () => {
    conflictRef.current = true;
    markConflict();
  };

  const resetConflict = () => {
    conflictRef.current = false;
    clearConflict();
  };

  const saveMutation = useMutation({
    mutationFn: (snapshot: Snapshot): Promise<AxiosResponse> => testingActivitiesAPI(
      testType,
      'autosave',
      { riaKey, payload: { activity: snapshot.activityRecord, replicates: snapshot.replicates } }
    ),
    // Other failures show as SaveStatus "Not saved", not as a toast.
    onError: (error) => {
      if (isEditConflict(error)) {
        recordConflict();
      }
    }
  });

  // Derived from state, not checked in the change handler, so the error shown and the
  // save gate always agree with the dates on screen.
  const isDateRangeValid = isDateRangeOrdered(
    toDate(activityRecord?.actualBeginDateTime),
    toDate(activityRecord?.actualEndDateTime)
  );

  const data = useMemo<Snapshot>(
    () => ({ activityRecord: activityRecord ?? {}, replicates }),
    [activityRecord, replicates]
  );

  const {
    markSaved, reconcileSaved, flush, flushAndRunExclusive, status
  } = useAutosave<Snapshot, AxiosResponse>({
    data,
    onSave: (snapshot) => {
      if (versionRef.current === undefined) {
        throw new Error('The activity version is missing. Reload before saving.');
      }
      return saveMutation.mutateAsync({
        ...snapshot,
        activityRecord: { ...snapshot.activityRecord, updateTimestamp: versionRef.current }
      });
    },
    onSaved: (response, sent) => {
      const { updateTimestamp } = response.data;
      if (typeof updateTimestamp !== 'string' || !updateTimestamp) {
        versionRef.current = undefined;
        recordConflict();
        throw new Error('The server did not return an activity version. Reload before editing again.');
      }
      versionRef.current = updateTimestamp;
      setActivityRecord((prev) => ({ ...prev, updateTimestamp }));
      return { ...sent, activityRecord: { ...sent.activityRecord, updateTimestamp } };
    },
    enabled: !!activityRecord
      && isEditable
      && !isReplicatesBlocked
      && isDateRangeValid,
    conflict: isConflict,
    isSavable: () => !conflictRef.current,
    isEqual: snapshotsEqual
  });

  // Load server state as already saved: hydration never PUTs.
  const hydrate = (server: ActivityRecordType, replicatesList: ReplicateType[]) => {
    versionRef.current = server.updateTimestamp;
    const record: ActivityRecordType = {
      testCategoryCode: server.testCategoryCode,
      riaComment: server.riaComment,
      actualBeginDateTime: server.actualBeginDateTime,
      actualEndDateTime: server.actualEndDateTime,
      updateTimestamp: server.updateTimestamp
    };
    setActivityRecord(record);
    setReplicates(replicatesList);
    markSaved({ activityRecord: record, replicates: replicatesList });
  };

  const updateActivityRecord = (edit: ActivityRecordType) => {
    setActivityRecord((prev) => ({ ...prev, ...edit }));
  };

  const runActivityMutation: RunActivityMutation = async (mutation, reconcileReplicates) => {
    if (mutationRunningRef.current) {
      throw new Error('Another edit is in progress. Try again when it finishes.');
    }
    if (conflictRef.current || !isEditable) {
      throw new Error('This activity cannot be edited until it is reloaded.');
    }
    mutationRunningRef.current = true;
    setIsActivityMutationRunning(true);
    try {
      const result = await flushAndRunExclusive(async () => {
        if (conflictRef.current) {
          throw new Error('An edit conflict was detected. Reload before continuing.');
        }
        if (versionRef.current === undefined) {
          throw new Error('The activity version is missing. Reload before editing.');
        }
        try {
          const response = await mutation(versionRef.current);
          let version: string;
          try {
            version = readActivityVersion(response);
            const reconciled = reconcileSaved((snapshot) => ({
              activityRecord: { ...snapshot.activityRecord, updateTimestamp: version },
              replicates: reconcileReplicates
                ? reconcileReplicates(response.data, snapshot.replicates)
                : snapshot.replicates
            }));
            setReplicates(reconciled.replicates);
          } catch (error) {
            versionRef.current = undefined;
            recordConflict();
            throw error;
          }
          versionRef.current = version;
          setActivityRecord((prev) => ({ ...prev, updateTimestamp: version }));
          return response.data;
        } catch (error) {
          if (isEditConflict(error)) {
            recordConflict();
          }
          throw error;
        }
      });
      if (!result.saved) {
        throw new Error('Pending edits could not be saved. Resolve them before continuing.');
      }
      return result.result;
    } catch (error) {
      if (isEditConflict(error)) {
        recordConflict();
      }
      throw error;
    } finally {
      mutationRunningRef.current = false;
      setIsActivityMutationRunning(false);
    }
  };

  const saveNow = async () => {
    if (conflictRef.current || mutationRunningRef.current) return false;
    const saved = await flush();
    return saved && !conflictRef.current && !mutationRunningRef.current;
  };

  return {
    activityRecord,
    updateActivityRecord,
    replicates,
    setReplicates,
    setReplicatesBlocked,
    hydrate,
    // Await before an action that reads the saved record (Complete test): true once
    // every edit, including one queued behind an in-flight save, is saved.
    saveNow,
    saveStatus: status,
    isDateRangeValid,
    isConflict,
    isActivityMutationRunning,
    requireReload: recordConflict,
    runActivityMutation,
    clearConflict: resetConflict
  };
};

export default useTestAutosave;
