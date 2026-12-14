import React, { useState, useMemo } from 'react';
import { type MRT_RowSelectionState } from 'material-react-table';
import * as Icons from '@carbon/icons-react';

import SearchResultTable, { type SearchTableAction } from '../../../../components/CONSEP/SearchResultTable';
import { getCspRequestListColumns, columnVisibilityLocalStorageKey } from './constants';

import type { CspRequestSearchResponseType } from '../../../../types/consep/CspRequestSearchType';
import type { PaginationInfoType, Sorting } from '../../../../types/SearchTypes';

type CspRequestTableProps = {
  data: CspRequestSearchResponseType[];
  paginationInfo: PaginationInfoType;
  sorting?: Sorting[];
  onExportData: () => void;
  isLoading?: boolean;
  onPageChange?: (pageIndex: number, pageSize: number) => void;
  onSortingChange?: (sorting: Sorting[]) => void;
};

const CspRequestTable = ({
  data,
  isLoading = false,
  paginationInfo,
  onPageChange,
  onExportData,
  onSortingChange,
  sorting
}: CspRequestTableProps) => {
  const [rowSelection, setRowSelection] = useState<MRT_RowSelectionState>({});
  const [prevData, setPrevData] = useState(data);

  // Reset row selection whenever new data is set
  if (prevData !== data) {
    setPrevData(data);
    setRowSelection({});
  }

  const selectedRows = useMemo(
    () => data.filter((_, index) => rowSelection[index]),
    [data, rowSelection]
  );

  const singleRowDisabledReason = (() => {
    if (selectedRows.length === 1) return undefined;
    return selectedRows.length === 0
      ? 'Select one request.'
      : 'You can only work with one request at a time.';
  })();

  // Activities, schedule, location, comments and owners screens are not built yet.
  const singleRowActions: SearchTableAction[] = [
    'Activities', 'Schedule', 'Location', 'Comments', 'Owners'
  ].map((label) => ({
    label,
    kind: 'tertiary',
    onClick: () => {},
    disabledReason: singleRowDisabledReason
  }));

  const actions: SearchTableAction[] = [
    ...singleRowActions,
    {
      label: 'Export Data',
      icon: (
        <Icons.DocumentExport size={16} className="consep-search-table-toolbar-button-icon" />
      ),
      kind: 'primary',
      onClick: () => onExportData()
    }
  ];

  return (
    <div className="csp-request-search-table-container">
      <SearchResultTable
        columns={getCspRequestListColumns()}
        data={data}
        paginationInfo={paginationInfo}
        sorting={sorting}
        isLoading={isLoading}
        onPageChange={onPageChange}
        onSortingChange={onSortingChange}
        rowSelection={rowSelection}
        onRowSelectionChange={setRowSelection}
        columnVisibilityLocalStorageKey={columnVisibilityLocalStorageKey}
        pinnedColumns={['reqId', 'seedlotDisplay']}
        actions={actions}
      />
    </div>
  );
};

export default CspRequestTable;
