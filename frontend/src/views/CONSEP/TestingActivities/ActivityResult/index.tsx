import React, { useEffect, useState, useRef } from 'react';
import {
  FlexGrid, Row, Column, ActionableNotification
} from '@carbon/react';
import * as Icons from '@carbon/icons-react';
import { useMutation } from '@tanstack/react-query';
import { AxiosError } from 'axios';

import GenericTable from '../../../../components/GenericTable';
import {
  ReplicateType, TestingActivityType, TestingTypes
} from '../../../../types/consep/TestingActivityType';
import testingActivitiesAPI from '../../../../api-service/consep/testingActivitiesAPI';
import isEditConflict from '../hooks/isEditConflict';
import { RunActivityMutation } from '../hooks/useTestAutosave';
import { getMccColumns, getPurityColumns, TABLE_TITLE } from './constants';

import './styles.scss';

type ActivityResultProp = {
  replicatesData: ReplicateType[],
  replicateType: TestingTypes,
  riaKey: number,
  isEditable: boolean,
  initValidationErrors: Record<string, string>,
  hideActions?: boolean,
  setAlert: (isSuccess: boolean, message: string) => void
  updateReplicates: (replicatesList: ReplicateType[]) => void
  // Invalid replicate cells block the page's autosave.
  onSaveBlockedChange: (isBlocked: boolean) => void
  runActivityMutation: RunActivityMutation
  requireReload: () => void
  tableBodyRef: React.RefObject<HTMLTableSectionElement | null>
}

const useReplicates = (
  riaKey: number,
  replicateType: TestingTypes,
  updateReplicates: (replicatesList: ReplicateType[]) => void,
  setAlert: (isSuccess: boolean, message: string) => void,
  runActivityMutation: RunActivityMutation,
  requireReload: () => void
) => {
  const [replicatesList, setReplicatesList] = useState<ReplicateType[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [validationErrors, setValidationErrors] = useState<Record<string, string | undefined>>({});
  const [showDeleteNotification, setShowDeleteNotification] = useState(false);

  const deleteReplicateMutation = useMutation({
    mutationFn: (replicateNumber: number) => runActivityMutation<TestingActivityType | number | null>(
      (version) => testingActivitiesAPI(
        replicateType,
        'deleteSingleReplicate',
        { riaKey, replicateNumber, version }
      )
    ),
    onSuccess: (data, replicateNumber) => {
      if ((replicateType === 'moistureTest'
        && (typeof data !== 'object' || data === null || !Array.isArray(data.replicatesList)))
        || (replicateType === 'purityTest' && typeof data !== 'number')) {
        requireReload();
        setAlert(false, 'The updated replicates were not returned. Reload before editing again.');
        return;
      }
      setAlert(true, 'Replicate deleted successfully');
      const updatedList = typeof data === 'object' && data !== null
        ? data.replicatesList
        : replicatesList.filter((row) => row.replicateNumber !== replicateNumber);
      setReplicatesList(updatedList);
      updateReplicates(updatedList);
    },
    onError: (error) => {
      if (!isEditConflict(error)) {
        setAlert(false, `Failed to delete replicate: ${(error as AxiosError).message}`);
      }
    }
  });

  const syncWithInitialData = (data: ReplicateType[]) => {
    setIsLoading(true);
    setReplicatesList(data);
    setIsLoading(false);
  };

  return {
    replicatesList,
    setReplicatesList,
    isLoading,
    validationErrors,
    setValidationErrors,
    showDeleteNotification,
    setShowDeleteNotification,
    deleteReplicateMutation,
    syncWithInitialData
  };
};

const ActivityResult = ({
  replicatesData, replicateType, riaKey, initValidationErrors,
  isEditable, hideActions = false, updateReplicates, setAlert, tableBodyRef, onSaveBlockedChange,
  runActivityMutation, requireReload
}: ActivityResultProp) => {
  const {
    replicatesList,
    setReplicatesList,
    isLoading,
    validationErrors,
    setValidationErrors,
    showDeleteNotification,
    setShowDeleteNotification,
    deleteReplicateMutation,
    syncWithInitialData
  } = useReplicates(riaKey, replicateType, updateReplicates, setAlert, runActivityMutation, requireReload);

  const replicatesListRef = useRef(replicatesList);
  replicatesListRef.current = replicatesList;

  const deleteReplicatesMutation = useMutation({
    mutationFn: (replicateNumbers: number[]) => runActivityMutation(
      (version) => testingActivitiesAPI(
        replicateType,
        'deleteMultipleReplicates',
        { riaKey, replicateNumbers, version }
      )
    ),
    onSuccess: () => {
      setAlert(true, 'Replicates deleted successfully');
      setReplicatesList([]);
      updateReplicates([]);
    },
    onError: (error) => {
      if (!isEditConflict(error)) {
        setAlert(false, `Failed to delete replicates: ${(error as AxiosError).message}`);
      }
    }
  });

  const isSaveBlocked = Object.values(validationErrors).some(Boolean);
  const canEdit = isEditable
    && !deleteReplicateMutation.isPending
    && !deleteReplicatesMutation.isPending;
  useEffect(() => {
    onSaveBlockedChange(isSaveBlocked);
  }, [isSaveBlocked]);

  // Hydrate when props differ from local (query/refetch). Skip parent echo of updateReplicates.
  useEffect(() => {
    if (JSON.stringify(replicatesData) === JSON.stringify(replicatesListRef.current)) {
      return;
    }
    syncWithInitialData(replicatesData);
  }, [replicatesData]);

  const addRow = () => {
    const newRow = { riaKey, replicateNumber: replicatesList.length + 1, replicateAccInd: 1 };
    const next = [...replicatesList, newRow];
    setReplicatesList(next);
    updateReplicates(next);
  };

  const handleAllClearData = () => {
    setShowDeleteNotification(true);
  };

  const deleteAllRows = () => {
    setShowDeleteNotification(false);
    deleteReplicatesMutation.mutate(replicatesList.map((item) => item.replicateNumber));
  };

  const deleteRow = (replicateNumber: number) => {
    deleteReplicateMutation.mutate(replicateNumber);
  };

  const actions = [
    {
      label: 'Clear data',
      icon: <Icons.TrashCan size={15} />,
      invisible: hideActions,
      action: handleAllClearData
    },
    {
      label: 'Accept all',
      icon: <Icons.CheckboxChecked size={15} />,
      invisible: hideActions,
      action: () => {
        const next = replicatesList.map((r) => ({ ...r, replicateAccInd: 1 }));
        setReplicatesList(next);
        updateReplicates(next);
      }
    },
    {
      label: 'Add row',
      icon: <Icons.AddAlt size={15} />,
      invisible: hideActions,
      action: addRow
    }
  ];

  const createReplicateList = (replicates: ReplicateType[]): ReplicateType[] => {
    switch (replicateType) {
      case 'moistureTest':
        return replicates.map((item) => ({
          ...item,
          dryWeight: ('containerAndDryWeight' in item) && item.containerAndDryWeight && item.containerWeight
            ? parseFloat((item.containerAndDryWeight - item.containerWeight).toFixed(4))
            : undefined,
          mcValue: ('freshSeed' in item) && item.freshSeed && item.dryWeight
            ? (Math.round(
              ((item.freshSeed - item.dryWeight) / item.freshSeed + Number.EPSILON) * 100
            )).toFixed(2)
            : undefined
        }));
      case 'purityTest': {
        return replicates.map((item) => ({
          ...item,
          purityValue:
          ('pureSeedWeight' in item) && item.pureSeedWeight && item.pureSeedWeight > 0
          && item.otherSeedWeight && item.inertMttrWeight
            ? (Math.round(
              (item.pureSeedWeight
                / (item.otherSeedWeight + item.inertMttrWeight + item.pureSeedWeight)) * 100
            )).toFixed(2)
            : undefined
        }));
      }
      default:
        break;
    }
    return replicatesList;
  };

  const updateRow = (row: ReplicateType) => {
    const updatedList = replicatesList.map((item) => (
      item.replicateNumber === row.replicateNumber
        ? { ...item, ...row }
        : item
    ));

    const next = createReplicateList(updatedList);
    setReplicatesList(next);
    updateReplicates(next);
  };

  const getTableColumns = () => {
    switch (replicateType) {
      case 'moistureTest':
        return getMccColumns(
          !canEdit,
          (num) => deleteRow(num),
          updateRow,
          Object.keys(validationErrors).length > 0 ? validationErrors : initValidationErrors,
          setValidationErrors
        );
      case 'purityTest':
        return getPurityColumns(
          !canEdit,
          hideActions,
          (num) => deleteRow(num),
          updateRow,
          Object.keys(validationErrors).length > 0 ? validationErrors : initValidationErrors,
          setValidationErrors
        );
      default:
        break;
    }
    return [];
  };

  return (
    <FlexGrid className="activity-result-container">
      {showDeleteNotification && (
        <ActionableNotification
          className="activity-result-notification"
          actionButtonLabel="Clear"
          aria-label="close notification"
          closeOnEscape
          kind="warning"
          onActionButtonClick={deleteAllRows}
          statusIconDescription="notification"
          title="Are you sure?"
          subtitle="This action will clear the data in the table."
        />
      )}
      <Row className="activity-result-actions">
        <Column sm={3} md={3} lg={5} className="activity-result-actions-title">
          <h3>{TABLE_TITLE}</h3>
        </Column>
        <Column sm={2} md={2} lg={4} className="activity-result-action-buttons">
          {actions.map(({
            label, icon, invisible, action
          }) => (
            <button
              key={label}
              className={canEdit ? 'action-item' : 'action-item-disabled'}
              onClick={action}
              type="button"
              aria-label={label}
              disabled={!canEdit}
              style={{ display: invisible ? 'none' : 'inline-flex' }}
            >
              {label}
              {icon}
            </button>
          ))}
        </Column>
      </Row>
      <Row>
        <GenericTable
          columns={getTableColumns()}
          data={createReplicateList(replicatesList)}
          isLoading={isLoading}
          enableEditing={canEdit}
          isCompacted
          enableSorting
          tableBodyRef={tableBodyRef}
        />
      </Row>
    </FlexGrid>
  );
};

export default ActivityResult;
