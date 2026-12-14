import ApiConfig from '../ApiConfig';
import { postSearch, toPaginatedResult } from '../searchAPI';

import { CspRequestSearchRequest } from '../../views/CONSEP/CspRequests/CspRequestSearch/definitions';
import {
  CspRequestSearchResponseType,
  CspRequestView,
  PaginatedCspRequestSearchResponseType
} from '../../types/consep/CspRequestSearchType';
import { SearchFilterGroup, SearchRequest } from '../../types/SearchTypes';
import { filterBuilder } from '../../utils/SearchFilterUtils';
import { padSeedlotNumber } from '../../utils/ConsepSearchUtils';

const MAX_PAGE_SIZE = 100;

export const CSP_REQUEST_TYPES = ['CSP', 'ASP', 'SSP', 'USP', 'RSP'];
export const CSP_REQUEST_STATUSES = ['PND', 'APP', 'ACT', 'COM', 'CAN', 'INC'];

/** Lists that cover every option filter nothing. */
const unlessAll = (values: string[] | undefined, all: string[]) => (
  values && all.every((v) => values.includes(v)) ? undefined : values
);

/** Planned/actual dates per request, or (always actual) one row per original owner. */
export const toCspRequestView = (form: CspRequestSearchRequest): CspRequestView => {
  if (form.perOwner) return 'OWNERS';
  return form.dates ?? 'ACTUAL';
};

/**
 * Translates the CSP request search screen's form state into a standard search
 * filter. All screen-specific rules live here; the endpoint stays generic.
 */
export const toCspRequestSearchFilter = (form: CspRequestSearchRequest): SearchFilterGroup => {
  const f = filterBuilder();

  // Request ID: first 11 characters are the request, the 12th (if any) is the item.
  // A request ID on its own identifies the request, so every other criterion is ignored.
  const requestId = form.requestId?.trim().toUpperCase();
  if (requestId) {
    f.eq('reqId', requestId.slice(0, 11));
    if (requestId.length >= 12) f.eq('itemId', requestId.charAt(11));
    return f.build();
  }

  f.eq('seedlotSample', form.seedlotNumber ? padSeedlotNumber(form.seedlotNumber.trim()) : undefined);
  f.eq('species', form.species);
  f.eq('requestYr', form.requestYear);
  f.inList('requestTypeSt', unlessAll(form.requestTypes, CSP_REQUEST_TYPES));
  f.inList('sprRqstStatusSt', unlessAll(form.requestStatuses, CSP_REQUEST_STATUSES));
  f.eq('sparFundSrceSt', form.fundingSource);

  if (form.priority === 'priority') f.add({ field: 'priorityDt', operator: 'IS_NOT_NULL' });
  if (form.priority === 'nonPriority') f.add({ field: 'priorityDt', operator: 'IS_NULL' });

  f.eq('extrctCliNumber', form.extractoryClientNumber);
  f.eq('extrctCliLocnCd', form.extractoryLocationCode);

  // The request agency of a CSP request is any owner of its seedlot.
  if (form.requestAgencyClientNumber) {
    const owner = filterBuilder()
      .eq('clientNumber', form.requestAgencyClientNumber)
      .eq('clientLocnCode', form.requestAgencyLocationCode)
      .build();
    f.add({ field: 'seedlotOwners', operator: 'EXISTS', where: owner });
  }

  f.dateRange('coneSeedRcvdDt', form.coneSeedReceivedFrom, form.coneSeedReceivedTo);
  f.dateRange('registeredDt', form.registeredFrom, form.registeredTo);
  f.dateRange('extrctDt', form.extractionFrom, form.extractionTo);
  f.dateRange('blendedDt', form.blendedFrom, form.blendedTo);
  f.dateRange('testingCmpltDt', form.testingFrom, form.testingTo);
  f.dateRange('processDt', form.processingFrom, form.processingTo);

  return f.build();
};

/**
 * Searches CSP requests through the standard search endpoint. When `unpaged` is
 * true (CSV export) every match comes back in one response.
 */
export const searchCspRequests = async (
  form: CspRequestSearchRequest,
  sortBy?: string,
  sortDirection: 'asc' | 'desc' = 'asc',
  unpaged: boolean = false,
  size: number = 20,
  page: number = 0
): Promise<PaginatedCspRequestSearchResponseType> => {
  const url = `${ApiConfig.cspRequests}/search?view=${toCspRequestView(form)}`;
  const base: SearchRequest = {
    filter: toCspRequestSearchFilter(form),
    sort: sortBy ? [{ field: sortBy, direction: sortDirection === 'desc' ? 'DESC' : 'ASC' }] : undefined
  };

  const request: SearchRequest = unpaged
    ? { ...base, unpaged: true }
    : { ...base, page, size: Math.min(size, MAX_PAGE_SIZE) };

  return toPaginatedResult(await postSearch<CspRequestSearchResponseType>(url, request));
};
