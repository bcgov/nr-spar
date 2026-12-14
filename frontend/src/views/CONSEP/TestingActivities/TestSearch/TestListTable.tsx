import React, { useState, useMemo } from 'react';
import { type MRT_RowSelectionState } from 'material-react-table';
import { Modal } from '@carbon/react';
import * as Icons from '@carbon/icons-react';

import SearchResultTable, { type SearchTableAction } from '../../../../components/CONSEP/SearchResultTable';
import TestHistory from './ToolbarControls/TestHistory';
import AddActivity from './ToolbarControls/AddActivity';
import CreateGermTray from './ToolbarControls/CreateGermTray';
import { getTestingActivityListColumns, columnVisibilityLocalStorageKey, isFamilyLot } from './constants';

import type { TestingSearchResponseType } from '../../../../types/consep/TestingSearchType';
import type { PaginationInfoType, Sorting } from '../../../../types/SearchTypes';

type TestListTableProp = {
  data: TestingSearchResponseType[];
  onAddActivitySuccess?: ((newActivity: TestingSearchResponseType) => void);
  paginationInfo: PaginationInfoType;
  sorting?: Sorting[];
  onExportData: () => void;
  isLoading?: boolean;
  onPageChange?: (pageIndex: number, pageSize: number) => void;
  onSortingChange?: (sorting: Sorting[]) => void;
};

const TestListTable = ({
  data,
  onAddActivitySuccess = () => {},
  isLoading = false,
  paginationInfo,
  onPageChange,
  onExportData,
  onSortingChange,
  sorting
}: TestListTableProp) => {
  const [rowSelection, setRowSelection] = useState<MRT_RowSelectionState>({});
  const [prevData, setPrevData] = useState(data);
  const [showTestHistory, setShowTestHistory] = useState(false);
  const [showAddActivity, setShowAddActivity] = useState(false);
  const [showCreateGermTray, setShowCreateGermTray] = useState(false);

  // Reset row selection whenever new data is set
  if (prevData !== data) {
    setPrevData(data);
    setRowSelection({});
  }

  const selectedRows = useMemo(
    () => data.filter((_, index) => rowSelection[index]),
    [data, rowSelection]
  );

  const getLotHeading = (suffix: string) => {
    if (selectedRows.length !== 1) return `Seedlot: ${suffix}`;
    const lot = selectedRows[0].seedlotDisplay;
    return `${isFamilyLot(lot) ? 'Familylot' : 'Seedlot'} ${lot}: ${suffix}`;
  };

  const getCreateGermTrayDisabledReason = () => {
    if (selectedRows.length === 0) {
      return 'Select one or more seedlots to create a germinator tray.';
    }

    const today = new Date();
    today.setHours(23, 59, 59, 999); // set to be end of the day

    const hasInvalidRow = selectedRows.some(
      (original) => {
        const withdrawalDate = original.seedWithdrawalDate
          ? new Date(original.seedWithdrawalDate)
          : null;

        return (
          // if seedlot has not withdrawn yet, withdrawal date is after today
          (!withdrawalDate || withdrawalDate > today)
          || original.germTestInd !== -1 // if not germ test
          || original.assignedTrayInd === -1 // if already assigned to a tray
        );
      }
    );

    if (hasInvalidRow) {
      return 'Could not create germinator tray. Possible reasons: '
        + 'Seed has not been withdrawn, not all tests are germination tests, '
        + 'and/or a germinator tray ID is already assigned.';
    }

    return undefined;
  };

  const singleRowDisabledReason = (() => {
    if (selectedRows.length === 1) return undefined;
    return selectedRows.length === 0
      ? 'Select one seedlot to view its test history or add activity.'
      : 'You can only view test history or add activity for one seedlot at a time.';
  })();

  const createGermTrayDisabledReason = getCreateGermTrayDisabledReason();

  const actions: SearchTableAction[] = [
    {
      label: 'Results',
      kind: 'tertiary',
      onClick: () => {}
    },
    {
      label: 'Observations',
      kind: 'tertiary',
      onClick: () => {}
    },
    {
      label: 'Test history',
      kind: 'tertiary',
      onClick: () => setShowTestHistory(true),
      disabledReason: singleRowDisabledReason
    },
    {
      label: 'Add activity',
      kind: 'tertiary',
      onClick: () => setShowAddActivity(true),
      disabledReason: singleRowDisabledReason
    },
    {
      label: 'Create germ tray',
      kind: 'tertiary',
      onClick: () => setShowCreateGermTray(true),
      disabledReason: createGermTrayDisabledReason,
      tooltipClassName: selectedRows.length > 0 && createGermTrayDisabledReason
        ? 'concep-test-search-create-germ-tray-tooltip'
        : ''
    },
    {
      label: 'Export Data',
      icon: (
        <Icons.DocumentExport size={16} className="consep-search-table-toolbar-button-icon" />
      ),
      kind: 'primary',
      onClick: () => onExportData()
    },
    {
      label: 'Filters',
      icon: <Icons.Filter size={16} className="consep-search-table-toolbar-button-icon" />,
      kind: 'primary',
      onClick: () => {}
    }
  ];

  return (
    <div className="concep-test-search-table-container">
      <Modal
        className="concep-test-history-modal"
        open={showTestHistory}
        passiveModal
        size="lg"
        modalHeading={getLotHeading('Test history')}
        onRequestClose={() => setShowTestHistory(false)}
        selectorsFloatingMenus={[
          // specify selectors for floating menus
          // that should remain accessible and on top of the modal
          '.MuiPopover-root',
          '.MuiPaper-root'
        ]}
      >
        {showTestHistory && (
          <TestHistory lotNumbers={selectedRows.map((row) => row.seedlotDisplay)} />
        )}
      </Modal>
      <Modal
        className="concep-add-activity-modal"
        open={showAddActivity}
        passiveModal
        size="lg"
        modalHeading={getLotHeading('Add activity')}
        onRequestClose={() => setShowAddActivity(false)}
        selectorsFloatingMenus={[
          '.MuiPopover-root',
          '.MuiPaper-root'
        ]}
      >
        {showAddActivity && (
          <AddActivity
            selectedRows={selectedRows}
            closeModal={() => setShowAddActivity(false)}
            onAddActivitySuccess={onAddActivitySuccess}
          />
        )}
      </Modal>
      <Modal
        className="concep-create-germ-tray-modal"
        open={showCreateGermTray}
        passiveModal
        size="sm"
        modalHeading="Create germination tray"
        onRequestClose={() => setShowCreateGermTray(false)}
      >
        {showCreateGermTray && (
          <CreateGermTray
            selectedRows={selectedRows}
            onClose={() => setShowCreateGermTray(false)}
          />
        )}
      </Modal>
      <SearchResultTable
        columns={getTestingActivityListColumns()}
        data={data}
        paginationInfo={paginationInfo}
        sorting={sorting}
        isLoading={isLoading}
        onPageChange={onPageChange}
        onSortingChange={onSortingChange}
        rowSelection={rowSelection}
        onRowSelectionChange={setRowSelection}
        columnVisibilityLocalStorageKey={columnVisibilityLocalStorageKey}
        pinnedColumns={['seedlotDisplay', 'requestItem']}
        actions={actions}
      />
    </div>
  );
};

export default TestListTable;
