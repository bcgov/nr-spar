import React, { useRef } from 'react';
import {
  type MRT_ColumnDef,
  type MRT_RowSelectionState,
  type MRT_TableInstance
} from 'material-react-table';
import {
  Button, Column, Row, Tooltip
} from '@carbon/react';

import GenericTable from '../../GenericTable';
import ShowHideColumnControl from '../ShowHideColumnControl';
import type { PaginationInfoType, Sorting } from '../../../types/SearchTypes';
import './styles.scss';

export type SearchTableAction = {
  label: string;
  kind: 'primary' | 'tertiary';
  icon?: React.ReactNode;
  onClick: () => void;
  /** When set, the button is disabled and this explains why in a tooltip. */
  disabledReason?: string;
  tooltipClassName?: string;
};

type SearchResultTableProps<T extends Record<string, any>> = {
  columns: MRT_ColumnDef<T>[];
  data: T[];
  paginationInfo: PaginationInfoType;
  sorting?: Sorting[];
  isLoading?: boolean;
  onPageChange?: (pageIndex: number, pageSize: number) => void;
  onSortingChange?: (sorting: Sorting[]) => void;
  rowSelection: MRT_RowSelectionState;
  onRowSelectionChange: (selection: MRT_RowSelectionState) => void;
  /** Remembers which columns the user has hidden. */
  columnVisibilityLocalStorageKey: string;
  /** Column ids kept visible on the left while scrolling sideways. */
  pinnedColumns?: string[];
  actions: SearchTableAction[];
};

/**
 * The results table shared by the CONSEP search screens: server-side paging and
 * sorting, row selection, pinned columns, a result count, toolbar action buttons
 * and the show/hide columns menu.
 */
const SearchResultTable = <T extends Record<string, any>>({
  columns,
  data,
  paginationInfo,
  sorting,
  isLoading = false,
  onPageChange,
  onSortingChange,
  rowSelection,
  onRowSelectionChange,
  columnVisibilityLocalStorageKey,
  pinnedColumns = [],
  actions
}: SearchResultTableProps<T>) => {
  const tableBodyRef = useRef<HTMLTableSectionElement>(null);

  const renderAction = ({
    label, kind, icon, onClick, disabledReason, tooltipClassName
  }: SearchTableAction) => {
    const button = (
      <Button
        key={label}
        onClick={onClick}
        kind={kind}
        aria-label={label}
        size="md"
        className="consep-search-table-toolbar-button"
        disabled={!!disabledReason}
      >
        {label}
        {icon}
      </Button>
    );

    if (!disabledReason) return button;

    return (
      <Tooltip key={label} label={disabledReason} align="right" className={tooltipClassName}>
        <span>{button}</span>
      </Tooltip>
    );
  };

  return (
    <Row className="consep-search-table">
      <GenericTable
        columns={columns}
        data={data}
        enablePagination
        manualPagination
        pageIndex={paginationInfo.pageNumber}
        pageSize={paginationInfo.pageSize}
        rowCount={paginationInfo.totalElements}
        onPaginationChange={onPageChange}
        enableRowSelection
        rowSelection={rowSelection}
        onRowSelectionChange={onRowSelectionChange}
        enableColumnPinning
        enableColumnResizing
        enableSorting
        manualSorting
        enableStickyHeader
        sorting={sorting}
        onSortingChange={onSortingChange}
        isLoading={isLoading}
        tableBodyRef={tableBodyRef}
        hideToolbar={false}
        initialState={{
          columnVisibility: JSON.parse(
            localStorage.getItem(columnVisibilityLocalStorageKey) || '{}'
          ),
          columnPinning: {
            left: ['mrt-row-select', ...pinnedColumns]
          },
          columnSizing: { 'mrt-row-select': 30 }
        }}
        renderTopToolbarCustomActions={() => (
          <div className="consep-search-table-title">{`Total search result: ${paginationInfo.totalElements}`}</div>
        )}
        renderToolbarInternalActions={({ table }) => (
          <Column>
            {actions.map(renderAction)}
            <ShowHideColumnControl
              table={table as MRT_TableInstance<T>}
              columnVisibilityLocalStorageKey={columnVisibilityLocalStorageKey}
            />
          </Column>
        )}
      />
    </Row>
  );
};

export default SearchResultTable;
