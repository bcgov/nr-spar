import React from 'react';
import { Link } from 'react-router-dom';
import { type MRT_ColumnDef, type MRT_Row } from 'material-react-table';

import ROUTES from '../../../../../routes/constants';
import { CrumbType } from '../../../../../components/Breadcrumbs/definitions';
import type {
  GermTraySearchRequest,
  GermTraySearchResultType
} from '../../../../../types/consep/GerminatorTrayType';
import { formatDateCell } from '../../TestSearch/constants';

export const GERM_TRAY_SEARCH_PAGE_ID = 'CONSEP_GERM_TRAY_SEARCH';
// Column choices are saved the same way as the criteria, under their own page id.
export const GERM_TRAY_COLUMNS_PAGE_ID = 'CONSEP_GERM_TRAY_SEARCH_COLUMNS';
export const TRAY_ID_BOXES = 4;
export const MAX_TRAY_ID = 99999;

export const germTraySearchCrumbs: CrumbType[] = [
  { name: 'CONSEP', path: ROUTES.CONSEP_FAVOURITE_ACTIVITIES },
  { name: 'Germination tray search', path: ROUTES.GERMINATION_TRAY_SEARCH }
];

export type DateRangeKey = 'actualStartDate' | 'germinatorEntry' | 'dryback' | 'stratStart';

/** The request fields of each from/to pair; both or neither must be entered. */
export const DATE_RANGES: Record<DateRangeKey, {
  label: string;
  from: keyof GermTraySearchRequest;
  to: keyof GermTraySearchRequest;
}> = {
  actualStartDate: { label: 'Actual start date', from: 'actualStartDateFrom', to: 'actualStartDateTo' },
  germinatorEntry: { label: 'Germinator entry', from: 'germinatorEntryFrom', to: 'germinatorEntryTo' },
  dryback: { label: 'Dryback', from: 'drybackFrom', to: 'drybackTo' },
  stratStart: { label: 'Stratification start', from: 'stratStartFrom', to: 'stratStartTo' }
};

/** An error message per invalid date pair: one side missing, or from after to. */
export const dateRangeErrors = (criteria: GermTraySearchRequest) => {
  const errors: Partial<Record<DateRangeKey, string>> = {};
  (Object.keys(DATE_RANGES) as DateRangeKey[]).forEach((key) => {
    const { label, from, to } = DATE_RANGES[key];
    const fromValue = criteria[from] as string | undefined;
    const toValue = criteria[to] as string | undefined;
    if (!fromValue && !toValue) return;
    if (!fromValue || !toValue) {
      errors[key] = `${label}: enter both the from and to dates`;
    } else if (fromValue > toValue) {
      errors[key] = `${label}: the from date must not be after the to date`;
    }
  });
  return errors;
};

export const LOT_PATTERN = /^(\d{5}|F[A-Z0-9]{1,12})$/i;
export const REQUEST_ID_PATTERN = /^[A-Z0-9]{11,12}$/i;

/** Labels for the filter tags, in display order. */
export const FILTER_LABELS: Record<keyof GermTraySearchRequest, string> = {
  germinatorTrayIds: 'Germ tray ID',
  testTypes: 'Test type',
  activityIds: 'Activity',
  seedlotOrFamilyLot: 'Lot #',
  germinatorEntryFrom: 'Entry from',
  germinatorEntryTo: 'Entry to',
  actualStartDateFrom: 'Actual start from',
  actualStartDateTo: 'Actual start to',
  species: 'Species',
  requestIdOrItem: 'Request ID',
  requestType: 'Request type',
  drybackFrom: 'Dryback from',
  drybackTo: 'Dryback to',
  stratStartFrom: 'Strat start from',
  stratStartTo: 'Strat start to'
};

type ResultColumn = {
  key: keyof GermTraySearchResultType;
  header: string;
  isDate?: boolean;
  size: number;
};

const RESULT_COLUMNS: ResultColumn[] = [
  { key: 'germinatorTrayId', header: 'Germ Tray #', size: 120 },
  { key: 'activityTypeCd', header: 'Type', size: 80 },
  {
 key: 'soakStartDate', header: 'Soak start', isDate: true, size: 120
},
  {
 key: 'soakEndDate', header: 'Soak end', isDate: true, size: 120
},
  {
 key: 'warmStratStartDate', header: 'Warm strat', isDate: true, size: 120
},
  {
 key: 'drybackStartDate', header: 'Dryback', isDate: true, size: 120
},
  {
 key: 'stratStartDate', header: 'Cold strat start', isDate: true, size: 140
},
  {
 key: 'germinatorEntry', header: 'Germinator entry', isDate: true, size: 150
},
  {
 key: 'revisedEndDate', header: 'Revised test end', isDate: true, size: 150
},
  { key: 'germinatorId', header: 'Germ ID', size: 100 }
];

const cellValue = (column: ResultColumn, row: GermTraySearchResultType) => {
  const value = row[column.key];
  if (column.isDate) return formatDateCell(value as string | null);
  return value ?? '';
};

export const maintainTrayLink = (trayIds: number[]) => (
  `${ROUTES.MAINTAIN_GERMINATION_TRAY_SCREEN}?trayIds=${trayIds.join(',')}`
);

export const germTrayColumns: MRT_ColumnDef<GermTraySearchResultType>[] = RESULT_COLUMNS.map(
  (column) => ({
    accessorKey: column.key,
    header: column.header,
    size: column.size,
    enableEditing: false,
    // Dates sort as yyyy-mm-dd strings, so null sorts first rather than throwing.
    ...(column.isDate ? { sortingFn: 'alphanumeric' as const } : {}),
    Cell: ({ row }: { row: MRT_Row<GermTraySearchResultType> }) => (column.key === 'germinatorTrayId'
      ? (
        <Link to={maintainTrayLink([row.original.germinatorTrayId])}>
          {row.original.germinatorTrayId}
        </Link>
      )
      : cellValue(column, row.original))
  })
);

/** CSV rows holding only the visible columns, headed as on screen. */
export const toExportRows = (
  rows: GermTraySearchResultType[],
  visibility: Record<string, boolean>
) => {
  const visible = RESULT_COLUMNS.filter((column) => visibility[column.key] !== false);
  return rows.map((row) => Object.fromEntries(
    visible.map((column) => [column.header, cellValue(column, row)])
  ));
};
