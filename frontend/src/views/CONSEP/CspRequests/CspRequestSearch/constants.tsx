import React from 'react';
import { type MRT_ColumnDef, MRT_Cell } from 'material-react-table';
import { Tag } from '@carbon/react';

import ROUTES from '../../../../routes/constants';
import { CrumbType } from '../../../../components/Breadcrumbs/definitions';
import ClientAndCodeInputTextType from '../../../../types/ClientAndCodeInputTextType';
import { CspRequestSearchResponseType } from '../../../../types/consep/CspRequestSearchType';
import {
  ExportColumn, formatDateCell, initialErrorValue, tableCellProps
} from '../../../../utils/ConsepSearchUtils';
import {
  CspRequestDateRange, CspRequestSearchRequest, CspRequestSearchValidation
} from './definitions';

export const CSP_REQUEST_SEARCH_PAGE_ID = 'CONSEP_CSP_REQUEST_SEARCH';

export const columnVisibilityLocalStorageKey = 'csp-request-table-columns-visibility';

export const cspRequestSearchCrumbs: CrumbType[] = [
  {
    name: 'CONSEP',
    path: ROUTES.CONSEP_FAVOURITE_ACTIVITIES
  },
  {
    name: 'CSP request search',
    path: ROUTES.CSP_REQUEST
  }
];

export const requestTypeLabels: Record<string, string> = {
  CSP: 'Cone and seed processing',
  ASP: 'Additional seed processing',
  SSP: 'Seed storage processing',
  USP: 'Unprocessed seed processing',
  RSP: 'Returned seed processing'
};

export const requestStatusLabels: Record<string, string> = {
  PND: 'Pending',
  APP: 'Approved',
  ACT: 'Active',
  COM: 'Complete',
  CAN: 'Cancelled',
  INC: 'Incomplete'
};

/** What the screen searches for until the user changes it (matches the legacy defaults). */
export const defaultSearchParams: CspRequestSearchRequest = {
  requestTypes: Object.keys(requestTypeLabels),
  requestStatuses: ['PND', 'APP', 'ACT', 'COM'],
  dates: 'ACTUAL'
};

export const dateRanges: CspRequestDateRange[] = [
  { label: 'Cone/seed received', from: 'coneSeedReceivedFrom', to: 'coneSeedReceivedTo' },
  { label: 'Registered', from: 'registeredFrom', to: 'registeredTo' },
  { label: 'Extraction', from: 'extractionFrom', to: 'extractionTo' },
  { label: 'Seed blending', from: 'blendedFrom', to: 'blendedTo' },
  { label: 'Testing', from: 'testingFrom', to: 'testingTo' },
  { label: 'Processing', from: 'processingFrom', to: 'processingTo' }
];

export const errorMessages = {
  seedlotNumber: 'Seedlot numbers are up to 5 digits',
  requestId: 'Request ID is 3 letters and 8 digits, e.g. CSP20250001',
  requestTypes: 'Select at least one request type',
  requestStatuses: 'Select at least one request status'
};

export const iniCspSearchValidation: CspRequestSearchValidation = {
  seedlotNumber: initialErrorValue,
  requestId: initialErrorValue,
  requestYear: initialErrorValue,
  requestTypes: initialErrorValue,
  requestStatuses: initialErrorValue,
  extractoryClient: initialErrorValue,
  extractoryLocation: initialErrorValue,
  requestAgencyClient: initialErrorValue,
  requestAgencyLocation: initialErrorValue
};

export const extractoryTextConfig: ClientAndCodeInputTextType = {
  useDefaultCheckbox: {
    name: 'csp-extractory-default',
    labelText: ''
  },
  agencyInput: {
    titleText: 'Extractory agency acronym',
    invalidText: 'Please choose a valid extractory agency, filter with agency number, name or acronym'
  },
  locationCode: {
    name: 'csp-extractory-location-code',
    labelText: 'Extractory location code'
  }
};

export const requestAgencyTextConfig: ClientAndCodeInputTextType = {
  useDefaultCheckbox: {
    name: 'csp-request-agency-default',
    labelText: ''
  },
  agencyInput: {
    titleText: 'Request agency acronym',
    invalidText: 'Please choose a valid request agency, filter with agency number, name or acronym'
  },
  locationCode: {
    name: 'csp-request-agency-location-code',
    labelText: 'Request agency location code'
  }
};

export const ADV_FILTER_LABELS: Partial<Record<keyof CspRequestSearchRequest, string>> = {
  requestTypes: 'Request type',
  requestStatuses: 'Request status',
  priority: 'Priority',
  dates: 'Critical dates',
  perOwner: 'Displayed data',
  fundingSource: 'Funding source',
  extractoryClientNumber: 'Extractory',
  extractoryLocationCode: 'Extractory location',
  requestAgencyClientNumber: 'Request agency',
  requestAgencyLocationCode: 'Request agency location',
  ...Object.fromEntries(dateRanges.flatMap((range) => [
    [range.from, `${range.label} (from)`],
    [range.to, `${range.label} (to)`]
  ]))
};

export const ADV_FILTER_KEYS = Object.keys(
  ADV_FILTER_LABELS
) as Array<keyof typeof ADV_FILTER_LABELS>;

const formatNumber = (value: number | null) => (value == null ? '' : value.toLocaleString());

const dateColumn = (
  accessorKey: keyof CspRequestSearchResponseType,
  header: string,
  size = 120
): MRT_ColumnDef<CspRequestSearchResponseType> => ({
  accessorKey,
  header,
  enableEditing: false,
  size,
  ...tableCellProps('left'),
  Cell: ({ cell }) => formatDateCell(cell.getValue<string | null>())
});

const numberColumn = (
  accessorKey: keyof CspRequestSearchResponseType,
  header: string,
  size = 110
): MRT_ColumnDef<CspRequestSearchResponseType> => ({
  accessorKey,
  header,
  enableEditing: false,
  size,
  ...tableCellProps(),
  Cell: ({ cell }) => formatNumber(cell.getValue<number | null>())
});

const textColumn = (
  accessorKey: keyof CspRequestSearchResponseType,
  header: string,
  size = 90
): MRT_ColumnDef<CspRequestSearchResponseType> => ({
  accessorKey,
  header,
  enableEditing: false,
  size,
  ...tableCellProps('left')
});

export const getCspRequestListColumns = (): MRT_ColumnDef<CspRequestSearchResponseType>[] => [
  textColumn('reqId', 'Request ID', 130),
  textColumn('seedlotDisplay', 'Lot #', 80),
  textColumn('species', 'Sp', 80),
  textColumn('seedlotClass', 'Class', 75),
  textColumn('sprRqstStsDsc', 'Status', 85),
  dateColumn('priorityDt', 'Priority Date', 125),
  numberColumn('noOfContainers', '# Containers', 130),
  numberColumn('clctnVolume', 'Cone Vol (hl)', 130),
  numberColumn('originalSeedQty', 'Orig Seed Qty (g)', 155),
  numberColumn('originalPotentialTrees', 'Orig Pot Trees (k)', 160),
  dateColumn('coneSeedRcvdDt', 'Received'),
  dateColumn('registeredDt', 'Registered'),
  dateColumn('extrctDt', 'Extracted'),
  dateColumn('blendedDt', 'Blended'),
  dateColumn('testingCmpltDt', 'Testing Complete', 155),
  dateColumn('processDt', 'Processed'),
  dateColumn('processngCmpltDt', 'Processing Complete', 175),
  dateColumn('lngtermStrgStDt', 'Storage Date', 125),
  textColumn('extrctCliAcrnm', 'Extractory', 110),
  textColumn('extrctCliLocnCd', 'Ext Loc', 85),
  textColumn('rqstCliAcrnm', 'Agency', 95),
  textColumn('rqstCliLocnCd', 'Agcy Loc', 95),
  textColumn('sparFundSrceDsc', 'Funding Source', 150),
  {
    accessorKey: 'multipleOwner',
    header: 'Multi Owner',
    enableEditing: false,
    size: 120,
    ...tableCellProps('left'),
    Cell: ({ cell }: { cell: MRT_Cell<CspRequestSearchResponseType> }) => (
      cell.getValue() === -1 ? (
        <Tag type="purple" size="sm">
          Multi
        </Tag>
      ) : null
    )
  },
  dateColumn('lstTscCmntDt', 'Last TSC Comment', 160),
  textColumn('extrctCliName', 'Extractory Name', 200),
  textColumn('extrctCliCity', 'Extractory City', 140),
  textColumn('rqstCliName', 'Agency Name', 200),
  textColumn('rqstCliCity', 'Agency City', 140),
  textColumn('requestComment', 'Request Comment', 1200)
];

type Row = CspRequestSearchResponseType;

const exportText = (header: string, pick: (row: Row) => string | null): ExportColumn<Row> => ({
  header,
  value: (row) => pick(row) ?? ''
});

const exportDate = (header: string, pick: (row: Row) => string | null): ExportColumn<Row> => ({
  header,
  value: (row) => formatDateCell(pick(row))
});

export const formatExportData: Record<string, ExportColumn<Row>> = {
  reqId: exportText('Request ID', (r) => r.reqId),
  seedlotDisplay: exportText('Lot #', (r) => r.seedlotDisplay),
  species: exportText('Sp', (r) => r.species),
  seedlotClass: exportText('Class', (r) => r.seedlotClass),
  sprRqstStsDsc: exportText('Status', (r) => r.sprRqstStsDsc),
  priorityDt: exportDate('Priority Date', (r) => r.priorityDt),
  noOfContainers: { header: '# Containers', value: (r) => r.noOfContainers },
  clctnVolume: { header: 'Cone Vol (hl)', value: (r) => r.clctnVolume },
  originalSeedQty: { header: 'Orig Seed Qty (g)', value: (r) => r.originalSeedQty },
  originalPotentialTrees: { header: 'Orig Pot Trees (k)', value: (r) => r.originalPotentialTrees },
  coneSeedRcvdDt: exportDate('Received', (r) => r.coneSeedRcvdDt),
  registeredDt: exportDate('Registered', (r) => r.registeredDt),
  extrctDt: exportDate('Extracted', (r) => r.extrctDt),
  blendedDt: exportDate('Blended', (r) => r.blendedDt),
  testingCmpltDt: exportDate('Testing Complete', (r) => r.testingCmpltDt),
  processDt: exportDate('Processed', (r) => r.processDt),
  processngCmpltDt: exportDate('Processing Complete', (r) => r.processngCmpltDt),
  lngtermStrgStDt: exportDate('Storage Date', (r) => r.lngtermStrgStDt),
  extrctCliAcrnm: exportText('Extractory', (r) => r.extrctCliAcrnm),
  extrctCliLocnCd: exportText('Ext Loc', (r) => r.extrctCliLocnCd),
  rqstCliAcrnm: exportText('Agency', (r) => r.rqstCliAcrnm),
  rqstCliLocnCd: exportText('Agcy Loc', (r) => r.rqstCliLocnCd),
  sparFundSrceDsc: exportText('Funding Source', (r) => r.sparFundSrceDsc),
  multipleOwner: exportText('Multi Owner', (r) => (r.multipleOwner === -1 ? 'Multi' : '')),
  lstTscCmntDt: exportDate('Last TSC Comment', (r) => r.lstTscCmntDt),
  extrctCliName: exportText('Extractory Name', (r) => r.extrctCliName),
  extrctCliCity: exportText('Extractory City', (r) => r.extrctCliCity),
  rqstCliName: exportText('Agency Name', (r) => r.rqstCliName),
  rqstCliCity: exportText('Agency City', (r) => r.rqstCliCity),
  requestComment: exportText('Request Comment', (r) => r.requestComment)
};
