import React, {
  useEffect, useMemo, useRef, useState
} from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { AxiosError } from 'axios';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  FlexGrid, Row, Column, InlineNotification, TextInput, TextArea, Modal
} from '@carbon/react';
import {
  Calculator, Checkmark, CheckmarkFilled, Humidity, Time
} from '@carbon/icons-react';

import ROUTES from '../../../../routes/constants';
import {
  calculateGerminationMetrics, getGerminationTestHeader, getGermCounts, getTestReplicates,
  patchGerminationTest, putGermCounts, updateRepAccepted
} from '../../../../api-service/consep/germinationTestAPI';
import { getGerminatorTrayContents } from '../../../../api-service/consep/germinatorTrayAPI';
import {
  GermCountSlotType, GermReplicateType, GerminationTestHeaderType
} from '../../../../types/consep/GerminationType';
import useAutosave from '../../../../hooks/useAutosave';
import useActivityConflict from '../hooks/useActivityConflict';
import isEditConflict from '../hooks/isEditConflict';

import Breadcrumbs from '../../../../components/Breadcrumbs';
import PageTitle from '../../../../components/PageTitle';
import StatusTag from '../../../../components/StatusTag';
import SaveStatus from '../../../../components/CONSEP/SaveStatus';
import EditConflictBanner from '../../../../components/CONSEP/EditConflictBanner';
import SummaryGrid, { type SummaryColumn } from '../../../../components/CONSEP/SummaryGrid';
import TestHistory from '../TestSearch/ToolbarControls/TestHistory';
import ButtonGroup from '../ButtonGroup';

import ActivityDates from './ActivityDates';
import DailyGermTable from './DailyGermTable';
import AbnormalsTable, { ABNORMAL_CATEGORIES } from './AbnormalsTable';
import DrybackModal from './DrybackModal';
import {
  getDefaultSeeds, validateCountDates, checkOverLimit, buildUpsertPayload,
  parseCountInput, formatPeakValue, withDayNumbers, ABNORMAL_MAX, REP_ABNORMAL_KEYS,
  ActivityDatesType, activityDatesFromHeader, buildHeaderUpdate, toLocalIsoDate,
  validateActivityDates
} from './utils';

import './styles.scss';

const emptySlots = (): GermCountSlotType[] => Array.from(
  { length: 13 },
  (_, i) => ({ slotIndex: i + 1 })
);

const defaultReplicates = (testCategoryCd?: string): GermReplicateType[] => Array.from(
  { length: 4 },
  (_, i) => ({
    replicateNumber: i + 1,
    totalNoSeeds: getDefaultSeeds(testCategoryCd),
    repAcceptedInd: 1,
    tolrncOvrrdeDesc: null
  })
);

// A family lot test carries the placeholder seedlot 00000.
const lotNumber = (data?: GerminationTestHeaderType) => (
  !data?.seedlotNumber || data.seedlotNumber === '00000'
    ? data?.familyLotNumber ?? '-'
    : data.seedlotNumber
);

const GerminationTestContent = ({ riaKey }: { riaKey?: string }) => {
  const navigate = useNavigate();

  const [header, setHeader] = useState<GerminationTestHeaderType>();
  // The newest header, readable before React rerenders: a date save queued behind one in
  // flight must lock on the timestamps that save just returned.
  const headerRef = useRef<GerminationTestHeaderType | undefined>(undefined);
  // eslint-disable-next-line react-hooks/refs
  headerRef.current = header;
  const [showTestHistory, setShowTestHistory] = useState(false);
  const [showDryback, setShowDryback] = useState(false);
  const [slots, setSlots] = useState<GermCountSlotType[]>(emptySlots());
  const [replicates, setReplicates] = useState<GermReplicateType[]>([]);
  const [alert, setAlert] = useState<{ isSuccess: boolean; message: string } | null>(null);
  // Only the re-render matters: it lets useAutosave re-check isSavable when a record appears.
  const [, setUpdateTimestampState] = useState<string | undefined>(undefined);
  // The lock value the next PUT sends. Kept in a ref as well as state: a save queued behind
  // an in-flight one (useAutosave serializes them) runs before React re-renders, and must
  // already carry the timestamp the first save returned (#2841).
  const updateTimestampRef = useRef<string | undefined>(undefined);
  const setUpdateTimestamp = (value: string | undefined) => {
    updateTimestampRef.current = value;
    setUpdateTimestampState(value);
  };
  // Hydration completes once both the germ-count query (200 or 404) and the
  // replicates query have settled — until then autosave must stay disabled,
  // otherwise the pre-hydration empty/default state would be saved as if it
  // were a real edit. Held in state so autosave re-evaluates its `enabled`
  // gate when it flips true.
  const [isHydrated, setIsHydrated] = useState(false);
  // The count day the abnormals table is showing (#2606). Sticky: set by moving
  // into a column of the germinants table, never cleared on the way out.
  const [selectedSlot, setSelectedSlot] = useState<number | null>(null);
  const { isConflict, markConflict, clearConflict } = useActivityConflict();
  const [activityDates, setActivityDates] = useState<ActivityDatesType>({});
  const [confirmComplete, setConfirmComplete] = useState(false);
  const [isCompleting, setIsCompleting] = useState(false);
  const markDatesSavedRef = useRef<(v: ActivityDatesType) => void>(() => {});
  const flushDatesRef = useRef<() => Promise<boolean>>(() => Promise.resolve(true));

  // Latest slots/replicates mirrored into refs so a hydration effect can hand
  // useAutosave a combined { slots, replicates } snapshot as already-saved,
  // even when only one half is being set in that effect. Mirroring during
  // render is the "latest ref" pattern — read only in effects below, never to
  // drive rendering — so the lint warning does not apply here.
  const slotsRef = useRef<GermCountSlotType[]>(slots);
  // eslint-disable-next-line react-hooks/refs
  slotsRef.current = slots;
  const replicatesRef = useRef<GermReplicateType[]>(replicates);
  // eslint-disable-next-line react-hooks/refs
  replicatesRef.current = replicates;
  // markSaved is created by useAutosave below, but the hydration effects run
  // after that hook on every render; a ref lets them call the latest instance.
  const markSavedRef = useRef<(v: { slots: GermCountSlotType[]; replicates: GermReplicateType[] }) => void>(
    () => {}
  );

  const queryClient = useQueryClient();
  const headerQuery = useQuery({
    queryKey: ['germination-test-header', riaKey],
    queryFn: () => getGerminationTestHeader(riaKey ?? ''),
    refetchOnMount: true
  });

  const germCountQuery = useQuery({
    queryKey: ['germ-counts', riaKey],
    queryFn: () => getGermCounts(riaKey ?? ''),
    retry: false,
    refetchOnMount: true
  });

  const replicatesQuery = useQuery({
    queryKey: ['test-replicates', riaKey],
    queryFn: () => getTestReplicates(riaKey ?? ''),
    retry: false,
    refetchOnMount: true
  });

  useEffect(() => {
    if (
      headerQuery.isFetched
      && headerQuery.status === 'error'
      && (headerQuery.error as AxiosError).response?.status === 404
    ) {
      navigate(ROUTES.FOUR_OH_FOUR);
    } else if (headerQuery.data) {
      setHeader(headerQuery.data);
      // Only a read rehydrates the dates: a PATCH response must not clobber
      // whatever was typed while it was in flight.
      const dates = activityDatesFromHeader(headerQuery.data);
      setActivityDates(dates);
      markDatesSavedRef.current(dates);
    }
    // headerQuery.data is included so a conflict-reload refetch (I5) that
    // returns a changed header — e.g. testCompleteInd flipping to 1 — actually
    // reapplies; status/isFetched alone can stay unchanged across a refetch.
  }, [headerQuery.status, headerQuery.isFetched, headerQuery.data]);

  // Hydrate slots: merge sparse API slots into the fixed 13-slot grid.
  // Sets state AND marks the resulting { slots, replicates } snapshot as
  // already-saved in the same effect (via refs for the replicates half), so
  // useAutosave's savedRef is never a render behind the hydrated data — the
  // C1 ghost-PUT root cause. germ-counts may legitimately 404 (no row yet):
  // isFetched (not data) is what settles this half.
  useEffect(() => {
    if (!germCountQuery.isFetched) {
      return;
    }

    const status = (germCountQuery.error as AxiosError | undefined)?.response?.status;
    if (germCountQuery.isError && status !== 404) {
      setAlert({
        isSuccess: false,
        message: 'Could not load germination counts. Try reloading the page.'
      });
      return;
    }

    let nextSlots = emptySlots();
    if (germCountQuery.data) {
      germCountQuery.data.slots.forEach((slot) => {
        nextSlots[slot.slotIndex - 1] = slot;
      });
      setUpdateTimestamp(germCountQuery.data.updateTimestamp);
    }
    nextSlots = withDayNumbers(nextSlots, headerQuery.data?.dayZero);
    setSlots(nextSlots);
    slotsRef.current = nextSlots;
    if (replicatesQuery.isFetched && headerQuery.data) {
      markSavedRef.current({ slots: nextSlots, replicates: replicatesRef.current });
      setIsHydrated(true);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [germCountQuery.isFetched, germCountQuery.data, germCountQuery.isError, germCountQuery.error]);

  const headerLoaded = !!headerQuery.data;
  const headerCategory = headerQuery.data?.testCategoryCd;
  // Hydrate replicates: API rows or category defaults (AC4). Same
  // set-state-then-markSaved discipline as the slots effect.
  useEffect(() => {
    if (!headerQuery.data || !replicatesQuery.isFetched) {
      return;
    }
    const fetched = replicatesQuery.data;
    const nextReplicates = (fetched && fetched.length > 0)
      ? fetched
      : defaultReplicates(headerQuery.data.testCategoryCd);
    setReplicates(nextReplicates);
    replicatesRef.current = nextReplicates;
    if (germCountQuery.isFetched) {
      // The header may land after the counts, so their day numbers are fixed here too.
      const nextSlots = withDayNumbers(slotsRef.current, headerQuery.data.dayZero);
      setSlots(nextSlots);
      slotsRef.current = nextSlots;
      markSavedRef.current({ slots: nextSlots, replicates: nextReplicates });
      setIsHydrated(true);
    }
    // Only the header fields used here: Calc rewrites the cached header, and rerunning on that
    // would put back the stale cached replicates over an Accept box just changed (#2756).
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [replicatesQuery.isFetched, replicatesQuery.data, headerLoaded, headerCategory]);

  // A begin-date save returns a new dayZero (#2756): renumber the count days so the table
  // shows them right away; the autosave then stores the corrected day numbers.
  const liveDayZero = header?.dayZero;
  useEffect(() => {
    if (!isHydrated || !liveDayZero) {
      return;
    }
    const nextSlots = withDayNumbers(slotsRef.current, liveDayZero);
    setSlots(nextSlots);
    slotsRef.current = nextSlots;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [liveDayZero]);

  const validationErrors = useMemo(() => ({
    ...validateCountDates(slots, activityDates.beginDate),
    ...checkOverLimit(slots, replicates)
  }), [slots, replicates, activityDates.beginDate]);

  // Any non-zero indicator counts: legacy CONSEP and updateGerminationTest both write -1
  // (#2841, same rule as #2784).
  const isCompleted = !!header?.testCompleteInd;
  const isAccepted = !!header?.acceptResultInd;
  // Completion locks UI interactions, but must not disable the autosave hooks:
  // handleComplete flushes pending edits before rereading and completing.
  const canAutosave = !isCompleted && !isAccepted && !isConflict;
  const isEditable = canAutosave && !isCompleting;

  // Falls back to the first dated day, which covers both "nothing selected yet"
  // (AC2: the screen opens showing a day's abnormals) and "the selected day's
  // date was just cleared", where the slot it points at no longer holds counts.
  const activeSlot = slots.find((slot) => slot.slotIndex === selectedSlot && slot.countDt)
    ?? slots.find((slot) => slot.countDt);

  const handleAbnormalChange = (
    repNumber: number,
    field: string,
    raw: string
  ) => {
    const parsed = parseCountInput(raw, ABNORMAL_MAX);
    if (parsed === null || !activeSlot) {
      return;
    }
    const repKey = REP_ABNORMAL_KEYS[repNumber - 1];
    setSlots(slots.map((slot) => (
      slot.slotIndex === activeSlot.slotIndex
        ? { ...slot, [repKey]: { ...slot[repKey], [field]: parsed } }
        : slot
    )));
  };

  const saveMutation = useMutation({
    mutationFn: (data: { slots: GermCountSlotType[]; replicates: GermReplicateType[] }) => (
      putGermCounts(
        riaKey ?? '',
        buildUpsertPayload(data.slots, data.replicates, updateTimestampRef.current)
      )
    ),
    onSuccess: (response) => {
      setUpdateTimestamp(response.updateTimestamp);
    },
    onError: (error) => {
      // Other failures show as SaveStatus "Not saved", not as a toast.
      if (isEditConflict(error)) {
        markConflict();
      }
    }
  });

  const autosaveData = useMemo(
    () => ({ slots, replicates }),
    [slots, replicates]
  );

  const { markSaved, flush, status: saveStatus } = useAutosave({
    data: autosaveData,
    onSave: async (data) => { await saveMutation.mutateAsync(data); },
    enabled:
      isHydrated
      && canAutosave
      && replicates.length > 0
      && Object.keys(validationErrors).length === 0,
    conflict: isConflict,
    // A record that already exists can be cleared back to no dates at all --
    // the PUT sends an empty `days` list and the backend blanks every slot.
    // A record that does not exist yet has nothing to clear, and saving one
    // would create an empty germ-count row for a test nobody has counted.
    // Checked live (the ref, not state): clearing the last date while the PUT
    // that creates the record is in flight, then leaving, must still send it.
    isSavable: (data) => data.slots.some((slot) => slot.countDt) || !!updateTimestampRef.current
  });

  // Keep the ref the hydration effects call pointing at the latest markSaved.
  // markSaved is a fresh closure each render but always mutates the same
  // savedRef inside useAutosave, so the hydration effects (which run after
  // this assignment on every commit) hand it the freshly hydrated snapshot —
  // never a stale pre-hydration closure. This replaces the old
  // [isHydrated]-keyed markSaved effect whose captured autosaveData lagged a
  // render behind and produced the C1 ghost PUT. Assigning during render (not
  // in an effect) is deliberate: effects run after render, so this guarantees
  // the ref is current before the hydration effects below fire this commit.
  // eslint-disable-next-line react-hooks/refs
  markSavedRef.current = markSaved;

  // Alt+Y: on to the next test on the same germinator tray (#2681), in the
  // tray's own order (seedlot, then request). Whatever was just typed is saved
  // first; anything that cannot be saved keeps the user here, because leaving
  // would drop it.
  const goToNextTrayTest = async () => {
    const trayId = header?.germinatorTrayId;
    if (!trayId) {
      return;
    }
    if (isConflict || Object.keys(validationErrors).length > 0) {
      setAlert({ isSuccess: false, message: 'Fix the errors on this test before moving to the next one.' });
      return;
    }
    try {
      // flush waits for a save in flight, then saves what is left; false means it
      // could not be saved, and leaving would drop it.
      if (!(await flush())) {
        setAlert({ isSuccess: false, message: 'Your latest changes are not saved. Fix them before moving to the next test.' });
        return;
      }
      const tests = await getGerminatorTrayContents(trayId);
      const current = tests.findIndex((test) => String(test.riaSkey) === riaKey);
      const next = current === -1 ? undefined : tests[current + 1];
      if (!next?.riaSkey) {
        setAlert({ isSuccess: true, message: 'This is the last test on the tray.' });
        return;
      }
      navigate(ROUTES.GERMINATION_TEST_RESULT.replace(':riaKey', String(next.riaSkey)));
    } catch (error) {
      setAlert({
        isSuccess: false,
        message: `Could not load the tray's tests: ${(error as AxiosError).message}`
      });
    }
  };
  const goToNextTrayTestRef = useRef(goToNextTrayTest);
  // eslint-disable-next-line react-hooks/refs
  goToNextTrayTestRef.current = goToNextTrayTest;
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      // `code`, not `key`: on a Mac Alt+Y types "¥".
      if (e.altKey && e.code === 'KeyY') {
        e.preventDefault();
        goToNextTrayTestRef.current();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  const calcMutation = useMutation({
    mutationFn: () => calculateGerminationMetrics(riaKey ?? ''),
    onSuccess: (fresh) => {
      // Not via the query cache: that would rehydrate the dates and drop an unsaved edit.
      headerRef.current = fresh;
      setHeader(fresh);
      setAlert(null);
    },
    onError: (error) => {
      const reason = ((error as AxiosError).response?.data as { message?: string } | undefined)
        ?.message;
      setAlert({ isSuccess: false, message: `Could not calculate: ${reason ?? (error as AxiosError).message}` });
    }
  });

  // A completed test locks the counts, but the technician can still include or
  // exclude a replicate and recalculate until the test is accepted (#2756).
  const canToggleAccept = isCompleted && !isAccepted && !isConflict;
  const acceptMutation = useMutation({
    mutationFn: (v: { repNumber: number; checked: boolean }) => (
      updateRepAccepted(riaKey ?? '', v.repNumber, v.checked ? 1 : 0)
    ),
    onSuccess: (_, v) => {
      const next = replicatesRef.current.map((rep) => (
        rep.replicateNumber === v.repNumber ? { ...rep, repAcceptedInd: v.checked ? 1 : 0 } : rep
      ));
      setReplicates(next);
      // Already saved by the PATCH: autosave must not see it as a pending edit.
      markSaved({ slots: slotsRef.current, replicates: next });
      // And in the cache: a later dayZero change (a Dryback start date) reruns the
      // replicate hydration from it, which would otherwise put the old toggle back.
      queryClient.setQueryData(['test-replicates', riaKey], next);
    },
    onError: (error) => {
      if (isEditConflict(error)) {
        markConflict();
        return;
      }
      setAlert({ isSuccess: false, message: `Could not update the replicate: ${(error as AxiosError).message}` });
    }
  });

  // Calc reads the saved counts, so whatever was just typed is saved first.
  const firstCountDt = slots.find((slot) => slot.countDt)?.countDt;
  const activityDateErrors = validateActivityDates(
    activityDates,
    firstCountDt,
    toLocalIsoDate(new Date()),
    header
  );

  const handleCalculate = async () => {
    // Dates first: a begin-date edit still pending would leave Calc on the old dayZero.
    if (
      // Only errors the user can fix block Calc: a locked legacy test may hold a count date
      // before its begin date and must still be recalculable.
      (isEditable && Object.keys(validationErrors).length > 0)
      // Unchanged dates flush as saved, so a locked test with legacy date gaps can still Calc;
      // an edited but invalid date cannot save, and blocks Calc.
      || !(await flushDatesRef.current())
      || !(await flush())
    ) {
      setAlert({ isSuccess: false, message: 'Fix the errors on this test before calculating.' });
      return;
    }
    calcMutation.mutate();
  };

  // Complete PATCHes the header (the backend sets Test End to now when it is empty). Through the
  // query cache so the dates rehydrate with that end date; nothing is pending, it all flushed.
  const completeMutation = useMutation({
    mutationFn: (fresh: GerminationTestHeaderType) => patchGerminationTest(riaKey ?? '', {
      ...buildHeaderUpdate(fresh, activityDatesFromHeader(fresh)),
      testCompleteInd: true
    }),
    onSuccess: (response) => {
      headerRef.current = response;
      setHeader(response);
      queryClient.setQueryData(['germination-test-header', riaKey], response);
      setIsCompleting(false);
      setAlert(null);
    },
    onError: (error) => {
      const axiosError = error as AxiosError<{ message?: string }>;
      setIsCompleting(false);
      if (axiosError.response?.status === 409) {
        markConflict();
        return;
      }
      setAlert({
        isSuccess: false,
        message: `Could not complete the test: ${axiosError.response?.data?.message ?? axiosError.message}`
      });
    }
  });

  // Out of tolerance only warns (#2915): there is no override box any more (#2682), so a hard
  // block would leave such a test impossible to complete.
  const handleComplete = async () => {
    setIsCompleting(true);
    if (
      Object.keys(validationErrors).length > 0
      || !(await flushDatesRef.current())
      || !(await flush())
    ) {
      setIsCompleting(false);
      setAlert({ isSuccess: false, message: 'Fix the errors on this test before completing it.' });
      return;
    }
    // Reread: the tolerance is derived from the counts just saved.
    const result = await headerQuery.refetch();
    if (!result.data || result.isError) {
      setIsCompleting(false);
      setAlert({ isSuccess: false, message: 'Could not reload the test before completing it.' });
      return;
    }
    if (result.data.repsOutOfTolerance) {
      setConfirmComplete(true);
    } else {
      completeMutation.mutate(result.data);
    }
  };

  // The modal saves the same RIA row (begin/end dates, update timestamp): this screen's
  // pending saves go first, and the header is reread after, so its next PATCH is not a 409.
  const openDryback = async () => {
    if (!(await flushDatesRef.current()) || !(await flush())) {
      setAlert({ isSuccess: false, message: 'Fix the errors on this test before opening Dryback.' });
      return;
    }
    setShowDryback(true);
  };

  // The modal stays up (and this screen locked under it) until the header is reread, so no
  // edit goes out with the pre-Dryback dates or RIA timestamp. A failed reread is treated
  // like a conflict: editing stays locked until Reload.
  const closeDryback = async () => {
    const result = await headerQuery.refetch();
    if (result.isError) {
      markConflict();
    }
    setShowDryback(false);
  };

  const handleReloadOnConflict = async () => {
    // Refetch the header too (I5): dayZero drives day-number calc and
    // testCompleteInd gates isEditable, so a stale header would leave both
    // wrong after a conflict reload.
    const [countResult] = await Promise.all([
      germCountQuery.refetch(),
      replicatesQuery.refetch(),
      headerQuery.refetch()
    ]);
    // germ-counts may legitimately 404 (no row yet); only a fresh read matters
    if (countResult.status === 'success' || countResult.status === 'error') {
      clearConflict();
    }
  };

  const headerMutation = useMutation({
    mutationFn: (dates: ActivityDatesType) => (
      patchGerminationTest(riaKey ?? '', buildHeaderUpdate(headerRef.current!, dates))
    ),
    onSuccess: (response) => {
      // Carries the new update timestamps the next PATCH must lock on.
      headerRef.current = response;
      setHeader(response);
    },
    onError: (error) => {
      const axiosError = error as AxiosError<{ message?: string }>;
      if (isEditConflict(error)) {
        markConflict();
        return;
      }
      setAlert({
        isSuccess: false,
        message: `Failed to save dates: ${axiosError.response?.data?.message ?? axiosError.message}`
      });
    }
  });

  // No pending gate: useAutosave serializes saves itself, and a gate would also block its
  // unmount flush of an edit made while a PATCH was in flight.
  const { markSaved: markDatesSaved, flush: flushDates } = useAutosave({
    data: activityDates,
    onSave: async (dates) => { await headerMutation.mutateAsync(dates); },
    enabled:
      !!header
      && canAutosave
      && Object.keys(activityDateErrors).length === 0
  });
  // Same latest-ref pattern as markSavedRef above, for the header effect.
  // eslint-disable-next-line react-hooks/refs
  markDatesSavedRef.current = markDatesSaved;
  // eslint-disable-next-line react-hooks/refs
  flushDatesRef.current = flushDates;

  const crumbs = [
    { name: 'CONSEP', path: ROUTES.CONSEP_FAVOURITE_ACTIVITIES },
    { name: 'Testing activities search', path: ROUTES.TESTING_REQUESTS_REPORT },
    { name: 'Testing list', path: ROUTES.TESTING_ACTIVITIES_LIST }
  ];

  // Same order and emphasis as the moisture screen's ActivitySummary.
  const summaryColumns: SummaryColumn<GerminationTestHeaderType>[] = [
    {
      key: 'activity', label: 'Activity', renderValue: (data) => data?.activityTypeCd ?? '', emphasize: true
    },
    { key: 'lot', label: 'Lot number', renderValue: lotNumber },
    { key: 'requestId', label: 'Request ID', renderValue: (data) => data?.requestId ?? '' },
    { key: 'species', label: 'Species', renderValue: (data) => data?.vegetationState ?? '' },
    { key: 'germTray', label: 'Germ tray', renderValue: (data) => data?.germinatorTrayId ?? '' },
    {
      key: 'testResult',
      label: 'Test result',
      renderValue: (data) => (data?.germinationPct == null ? '' : String(data.germinationPct)),
      emphasize: true
    }
  ];

  const buttons = [
    {
      id: 'germination-calc',
      text: 'Calc',
      kind: 'primary',
      size: 'lg',
      icon: Calculator,
      // Recalculating stays open on a completed test; accepting locks it (#2756).
      disabled: isAccepted || isConflict || isCompleting || calcMutation.isPending || acceptMutation.isPending,
      action: handleCalculate
    },
    {
      id: 'germination-complete',
      text: 'Complete test',
      kind: 'tertiary',
      size: 'lg',
      icon: Checkmark,
      disabled: isCompleted || isAccepted || isConflict || isCompleting || completeMutation.isPending
        || calcMutation.isPending || acceptMutation.isPending,
      action: handleComplete
    },
    // Business rule: the dryback screen is for G64 tests only.
    ...(header?.activityTypeCd === 'G64' ? [{
      id: 'germination-dryback',
      text: 'Dryback',
      kind: 'tertiary',
      size: 'lg',
      icon: Humidity,
      // Same lock as Calc: it moves the test's dates, so not once accepted, nor while
      // a Calc or Accept toggle is still working from the current dates.
      disabled: isAccepted || isConflict || isCompleting || calcMutation.isPending || acceptMutation.isPending,
      action: openDryback
    }] : []),
    {
      id: 'germination-test-history',
      text: 'Test history',
      kind: 'tertiary',
      size: 'lg',
      icon: Time,
      action: () => setShowTestHistory(true)
    }
  ];

  return (
    <FlexGrid className="consep-germination-content">
      {isConflict && <EditConflictBanner onReload={handleReloadOnConflict} />}
      {alert?.message && (
        <InlineNotification
          lowContrast
          className="consep-germination-content-alert"
          kind={alert.isSuccess ? 'success' : 'error'}
          title={alert.isSuccess ? 'Success' : 'Error'}
          subtitle={alert.message}
        />
      )}
      <Row className="consep-germination-content-breadcrumb">
        <Breadcrumbs crumbs={crumbs} />
      </Row>
      {/* A missing test redirects to 404 (see the effect above). Any other
          header failure — the Oracle API being unreachable, say — has to be
          said out loud, or the screen below just renders empty. */}
      {headerQuery.isError && (headerQuery.error as AxiosError).response?.status !== 404 && (
        <InlineNotification
          lowContrast
          kind="error"
          title="Could not load this germination test"
          subtitle="The test details are unavailable right now. Try reloading the page."
        />
      )}
      {/* Title (and everything below) is gated on the header having loaded:
          the header card, table hydration and day-number calculations all
          depend on header fields (e.g. dayZero), so rendering them
          before header exists would show stale/blank data and let a user
          interact with the table before day numbers can be computed. */}
      {header && (
        <>
          <Modal
            className="concep-test-history-modal"
            open={showTestHistory}
            passiveModal
            size="lg"
            modalHeading={`${!header.seedlotNumber || header.seedlotNumber === '00000' ? 'Familylot' : 'Seedlot'} ${lotNumber(header)}: Test history`}
            onRequestClose={() => setShowTestHistory(false)}
            selectorsFloatingMenus={['.MuiPopover-root', '.MuiPaper-root']}
          >
            {showTestHistory && (
              <TestHistory
                lotNumbers={[lotNumber(header)]}
                testTypes={[header.activityTypeCd]}
              />
            )}
          </Modal>
          <Modal
            open={confirmComplete}
            danger
            size="sm"
            modalHeading="Replicates out of tolerance"
            primaryButtonText="Complete anyway"
            secondaryButtonText="Cancel"
            onRequestClose={() => {
              setConfirmComplete(false);
              setIsCompleting(false);
            }}
            onRequestSubmit={() => {
              setConfirmComplete(false);
              completeMutation.mutate(headerRef.current!);
            }}
          >
            <p>
              {`Replicate(s) ${header.repsOutOfTolerance ?? ''} are out of tolerance. Complete the test anyway?`}
            </p>
          </Modal>
          {showDryback && riaKey && (
            <DrybackModal
              riaKey={riaKey}
              summary={{
                activity: header.activityTypeCd,
                lot: lotNumber(header),
                species: header.vegetationState ?? ''
              }}
              stratStartDt={header.stratStartDt}
              onClose={closeDryback}
            />
          )}
          <Row className="consep-germination-content-title">
            <PageTitle title={`Germination test result for lot ${lotNumber(header)}`} />
            <>
              {isCompleted && <StatusTag type="Completed" renderIcon={CheckmarkFilled} />}
              {isAccepted && <StatusTag type="Accepted" renderIcon={CheckmarkFilled} />}
            </>
            <SaveStatus
              status={saveStatus}
              onRetry={flush}
              onReload={handleReloadOnConflict}
              compactConflict
            />
          </Row>
          <Row className="consep-germination-content-summary">
            <SummaryGrid
              item={header}
              isFetching={headerQuery.isFetching}
              columns={summaryColumns}
            />
          </Row>
          {/* The Figma result panel, between the summary and the tables: a row of
              small fields over the comments, drawn with the moisture screen's input
              style. GV and PV (#2756), Reps out of tolerance (#2915); Category, Rank and
              Germinator ID join this row in their own tickets. */}
          <Row className="consep-germination-content-results">
            <Column>
              <div className="germ-result-panel">
                <div className="germ-result-fields">
                  <div className="germ-result-field">
                    <TextInput
                      id="germ-header-gv"
                      labelText="GV"
                      value={header.germinationValue ?? ''}
                      readOnly
                      size="sm"
                    />
                  </div>
                  <div className="germ-result-field">
                    <TextInput
                      id="germ-header-pv"
                      labelText="PV"
                      value={formatPeakValue(header.peakValueGrmPct, header.peakValueNoDays)}
                      readOnly
                      size="sm"
                    />
                  </div>
                  <div className="germ-result-field germ-result-field-wide">
                    <TextInput
                      id="germ-header-reps-out-of-tolerance"
                      labelText="Reps out of tolerance"
                      value={header.repsOutOfTolerance ?? ''}
                      readOnly
                      size="sm"
                    />
                  </div>
                </div>
                <div className="germ-result-comments">
                  {/* Read-only until editing comments is ticketed for this screen. */}
                  <TextArea
                    id="germ-header-comments"
                    labelText="Comments"
                    rows={1}
                    value={header.riaComment ?? ''}
                    readOnly
                  />
                </div>
              </div>
            </Column>
          </Row>
          <ActivityDates
            header={header}
            dates={activityDates}
            errors={activityDateErrors}
            isEditable={isEditable}
            onChange={(field, isoDate) => (
              setActivityDates((prev) => ({ ...prev, [field]: isoDate }))
            )}
          />
          {/* Long soak/strat can put day zero after some counts: Calc adds those days to the
              germination % but not to the peak value, so say so. */}
          {slots.some((slot) => slot.countDt && slot.dayNoOfTest != null && slot.dayNoOfTest <= 0) && (
            <InlineNotification
              lowContrast
              hideCloseButton
              kind="warning"
              title="Count dates on or before day 0"
              subtitle="Some count dates fall on or before test day 0 (begin date plus soak and stratification hours). They count towards germination % but not towards the peak value."
            />
          )}
          <Row className="consep-germination-content-table">
            <Column>
              <DailyGermTable
                slots={slots}
                replicates={replicates}
                dayZero={header.dayZero}
                isEditable={isEditable}
                validationErrors={validationErrors}
                onSlotsChange={setSlots}
                onReplicatesChange={setReplicates}
                onSlotSelect={setSelectedSlot}
                isHydrated={isHydrated}
                firstAbnormalCode={ABNORMAL_CATEGORIES[0].code}
                onAcceptToggle={canToggleAccept
                  ? (repNumber, checked) => acceptMutation.mutate({ repNumber, checked })
                  : undefined}
              />
            </Column>
          </Row>
          <Row className="consep-germination-content-table">
            <Column>
              <AbnormalsTable
                slot={activeSlot}
                replicates={replicates}
                isEditable={isEditable}
                validationErrors={validationErrors}
                onAbnormalChange={handleAbnormalChange}
              />
            </Column>
          </Row>
          {/* Other legacy action buttons (Final/Rank/Curve/Copy results/...) are
              still out of scope. */}
          <ButtonGroup buttons={buttons} />
        </>
      )}
    </FlexGrid>
  );
};

/**
 * Remounted per test: `header`, `slots`, `replicates`, the update timestamp and
 * the hydration gate are all per-RIA state, and React Router reuses the element
 * across a param change. Without the key, navigating between two germination
 * tests would leave the previous test's table on screen and editable while the
 * new queries load, and an edit in that window would autosave the old snapshot
 * (and old lock timestamp) onto the new RIA.
 */
const GerminationContent = () => {
  const { riaKey } = useParams();
  return <GerminationTestContent key={riaKey} riaKey={riaKey} />;
};

export default GerminationContent;
