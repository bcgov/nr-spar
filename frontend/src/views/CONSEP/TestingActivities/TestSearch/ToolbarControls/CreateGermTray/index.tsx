import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Checkbox, Button, InlineNotification } from '@carbon/react';
import { useMutation } from '@tanstack/react-query';
import ROUTES from '../../../../../../routes/constants';
import { assignGerminatorTrays } from '../../../../../../api-service/consep/germinatorTrayAPI';
import { GermTrayCreateResponseType } from '../../../../../../types/consep/GerminatorTrayType';
import EditConflictBanner from '../../../../../../components/CONSEP/EditConflictBanner';
import isEditConflict from '../../../hooks/isEditConflict';
import { GermTrayOptions, CreateGermTrayProps, CreateGermTrayRequest } from './definitions';
import './styles.scss';

const CreateGermTray = (
  {
    selectedRows,
    onClose,
    onConflictReload
  }: CreateGermTrayProps
) => {
  const [options, setOptions] = useState<GermTrayOptions>({
    printDishLabels: false,
    printGerminationTrayLabels: false,
    printGerminationCoverSheet: false,
    printGerminationTestRecord: false
  });
  const [alert, setAlert] = useState<{
    status: 'error' | 'info' | 'success' | 'warning';
    message: string;
  } | null>(null);
  const [isConflict, setIsConflict] = useState(false);
  const navigate = useNavigate();

  const createGerminatorTrayMutation = useMutation({
    mutationFn: (payload: CreateGermTrayRequest[]) => assignGerminatorTrays(payload),
    onSuccess: (data: GermTrayCreateResponseType[]) => {
      // The ids go in the URL, so a refresh or the back button can load the trays again.
      const trayIds = data.map((tray) => tray.germinatorTrayId).join(',');
      navigate(`${ROUTES.MAINTAIN_GERMINATION_TRAY_SCREEN}?trayIds=${trayIds}`);
    },
    onError: (error: any) => {
      if (isEditConflict(error)) {
        setAlert(null);
        setIsConflict(true);
        return;
      }
      const message = error.response?.data?.message || error.message || 'Assign germinator trays API request failed';
      setAlert({ status: 'error', message });
    }
  });

  const handleCheckboxChange = (key: keyof GermTrayOptions) => {
    setOptions((prev) => ({
      ...prev,
      [key]: !prev[key]
    }));
  };

  const handleSubmit = () => {
    if (isConflict || createGerminatorTrayMutation.isPending) return;
    if (selectedRows.some((row) => row.activityUpdateTimestamp === undefined)) {
      setAlert({ status: 'error', message: 'Activity version is missing. Refresh the search results and try again.' });
      return;
    }
    const requestPayload: CreateGermTrayRequest[] = selectedRows.map((row) => ({
      activityTypeCd: row.activityTypeCd,
      riaSkey: row.riaSkey,
      actualBeginDtTm: row.actualBeginDtTm,
      activityUpdateTimestamp: row.activityUpdateTimestamp
    }));
    createGerminatorTrayMutation.mutate(requestPayload);
  };

  const handleConflictReload = async () => {
    setAlert(null);
    try {
      await onConflictReload();
      onClose();
    } catch {
      setAlert({
        status: 'error',
        message: 'Failed to reload the latest search results. Please try again.'
      });
    }
  };

  return (
    <div className="consep-create-germ-tray-modal">
      {isConflict && <EditConflictBanner onReload={handleConflictReload} />}
      {alert?.message && (
        <InlineNotification
          className="consep-create-germ-tray-modal-alert"
          lowContrast
          kind={alert.status}
          subtitle={alert?.message}
        />
      )}
      <div className="consep-create-germ-tray-options">
        <Checkbox
          id="print-dish-labels"
          labelText="Print dish labels"
          checked={options.printDishLabels}
          onChange={() => handleCheckboxChange('printDishLabels')}
        />
        <Checkbox
          id="print-germination-tray-labels"
          labelText="Print germination tray labels"
          checked={options.printGerminationTrayLabels}
          onChange={() => handleCheckboxChange('printGerminationTrayLabels')}
        />
        <Checkbox
          id="print-germination-cover-sheet"
          labelText="Print germination cover sheet"
          checked={options.printGerminationCoverSheet}
          onChange={() => handleCheckboxChange('printGerminationCoverSheet')}
        />
        <Checkbox
          id="print-germination-test-record"
          labelText="Print germination test record"
          checked={options.printGerminationTestRecord}
          onChange={() => handleCheckboxChange('printGerminationTestRecord')}
        />
      </div>
      <div className="consep-create-germ-tray-actions">
        <Button kind="secondary" onClick={onClose}>
          Cancel
        </Button>
        <Button
          kind="primary"
          onClick={handleSubmit}
          disabled={createGerminatorTrayMutation.isPending || isConflict}
        >
          Create germination tray
        </Button>
      </div>
    </div>
  );
};

export default CreateGermTray;
