import React, {
  ChangeEvent,
  useRef,
  useState
} from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  FlexGrid,
  Row,
  Column,
  Button,
  ComboBox,
  TextInput,
  InlineNotification
} from '@carbon/react';
import { Search, Filter } from '@carbon/icons-react';

import Breadcrumbs from '../../../../components/Breadcrumbs';
import PageTitle from '../../../../components/PageTitle';
import SearchFilterTags, { type SearchFilterTag } from '../../../../components/CONSEP/SearchFilterTags';
import SearchTablePlaceholder from '../../../../components/CONSEP/SearchTablePlaceholder';
import getVegCodes from '../../../../api-service/vegetationCodeAPI';
import { searchErrorMessage } from '../../../../api-service/searchAPI';
import { searchCspRequests } from '../../../../api-service/consep/cspRequestSearchAPI';
import useSavedSearchCriteria from '../../../../hooks/useSavedSearchCriteria';
import ComboBoxEvent from '../../../../types/ComboBoxEvent';
import type {
  CspRequestSearchResponseType,
  PaginatedCspRequestSearchResponseType
} from '../../../../types/consep/CspRequestSearchType';
import type { PaginationInfoType, Sorting } from '../../../../types/SearchTypes';
import { getMultiOptList } from '../../../../utils/MultiOptionsUtils';
import {
  exportSearchResultsCsv,
  formatDateCell,
  getErrorMessage,
  hasValidationErrors,
  initialErrorValue,
  padSeedlotNumber,
  toInputValue,
  updateSearchParams,
  validateRequestYear
} from '../../../../utils/ConsepSearchUtils';
import { THREE_HALF_HOURS, THREE_HOURS } from '../../../../config/TimeUnits';
import CspRequestTable from './CspRequestTable';
import AdvancedFilters from './AdvancedFilter';
import {
  ADV_FILTER_KEYS,
  ADV_FILTER_LABELS,
  CSP_REQUEST_SEARCH_PAGE_ID,
  columnVisibilityLocalStorageKey,
  cspRequestSearchCrumbs,
  dateRanges,
  defaultSearchParams,
  errorMessages,
  formatExportData,
  iniCspSearchValidation,
  requestStatusLabels,
  requestTypeLabels
} from './constants';
import { CspRequestSearchRequest, CspRequestSearchValidation } from './definitions';
import '../../../../styles/consep-search.scss';
import './styles.scss';

const VALIDATION_ERROR_MESSAGE = 'Errors must be fixed before searching or saving search criteria.';
const REQUEST_ID_PATTERN = /^[A-Z]{3}\d{8}\s?$/;
const DATE_KEYS = new Set(dateRanges.flatMap((range) => [range.from, range.to]));

const sameList = (a?: string[], b?: string[]) => (
  [...(a ?? [])].sort().join() === [...(b ?? [])].sort().join()
);

const CspRequestSearch = () => {
  const [hasSearched, setHasSearched] = useState(false);
  const [searchParams, setSearchParams] = useState<CspRequestSearchRequest>(defaultSearchParams);
  const [sorting, setSorting] = useState<Sorting[]>([]);
  const [validateSearch, setValidateSearch] = useState<CspRequestSearchValidation>(
    iniCspSearchValidation
  );
  const [openAdvSearch, setOpenAdvSearch] = useState(false);
  const advSearchRef = useRef<HTMLButtonElement>(null);
  const [showFilters, setShowFilters] = useState(true);
  const [clientInputsResetKey, setClientInputsResetKey] = useState(0);
  const [searchResults, setSearchResults] = useState<CspRequestSearchResponseType[]>([]);
  const [paginationInfo, setPaginationInfo] = useState<PaginationInfoType>({
    totalElements: 0,
    totalPages: 0,
    pageNumber: 0,
    pageSize: 100
  });
  const [alert, setAlert] = useState<{
    status: 'error' | 'info' | 'success' | 'warning';
    message: string;
  } | null>(null);

  const resetAlert = () => {
    if (alert) {
      setAlert(null);
    }
  };

  const toggleFilters = () => {
    setShowFilters((visible) => !visible);
    setOpenAdvSearch(false);
  };

  const vegCodeQuery = useQuery({
    queryKey: ['vegetation-codes'],
    queryFn: getVegCodes,
    select: (data) => getMultiOptList(data, true, true),
    staleTime: THREE_HOURS,
    gcTime: THREE_HALF_HOURS
  });

  const savedCriteria = useSavedSearchCriteria<CspRequestSearchRequest>({
    pageId: CSP_REQUEST_SEARCH_PAGE_ID,
    onLoad: (saved) => {
      setSearchParams({ ...defaultSearchParams, ...saved });
      setClientInputsResetKey((prev) => prev + 1);
    },
    onSaved: () => setAlert({ status: 'success', message: 'Search criteria saved.' }),
    onSaveError: (message) => setAlert({ status: 'error', message })
  });

  const { markUserEdited } = savedCriteria;

  const setUserEditedSearchParams: React.Dispatch<
    React.SetStateAction<CspRequestSearchRequest>
  > = (value) => {
    markUserEdited();
    setSearchParams(value);
    resetAlert();
  };

  const searchMutation = useMutation({
    mutationFn: ({
      filter,
      page = 0,
      size = 100,
      sortBy,
      sortDirection
    }: {
      filter: CspRequestSearchRequest;
      page?: number;
      size?: number;
      sortBy?: string;
      sortDirection?: 'asc' | 'desc';
    }) => searchCspRequests(filter, sortBy, sortDirection, false, size, page),
    onMutate: () => {
      resetAlert();
      setHasSearched(true);
    },
    onSuccess: (data: PaginatedCspRequestSearchResponseType) => {
      setSearchResults(data.content);
      setPaginationInfo({
        totalElements: data.totalElements,
        totalPages: data.totalPages,
        pageNumber: data.pageNumber,
        pageSize: data.pageSize
      });
    },
    onError: (error: unknown) => {
      const detail = searchErrorMessage(error);
      setAlert({
        status: 'error',
        message: detail ? `Search failed with the error: ${detail}` : 'Search failed.'
      });
    }
  });

  const exportMutation = useMutation({
    mutationFn: ({ filter, sortBy, sortDirection }: {
      filter: CspRequestSearchRequest;
      sortBy?: string;
      sortDirection?: 'asc' | 'desc';
    }) => searchCspRequests(filter, sortBy, sortDirection, true),
    onSuccess: (data: PaginatedCspRequestSearchResponseType) => {
      exportSearchResultsCsv(
        data.content,
        formatExportData,
        columnVisibilityLocalStorageKey,
        'CSP_Request_Search'
      );
    },
    onError: (error: unknown) => {
      const message = searchErrorMessage(error) ?? 'Unknown error';
      setAlert({
        status: 'error',
        message: `Failed to export data: ${message}`
      });
    }
  });

  const runSearch = (page = 0, size = paginationInfo.pageSize, sort = sorting[0]) => {
    searchMutation.mutate({
      filter: searchParams,
      page,
      size,
      sortBy: sort?.id,
      sortDirection: sort?.desc ? 'desc' : 'asc'
    });
  };

  const handleSortingChange = (newSorting: Sorting[]) => {
    setSorting(newSorting);
    runSearch(paginationInfo.pageNumber, paginationInfo.pageSize, newSorting[0]);
  };

  const handlePageChange = (pageIndex: number, pageSize: number) => {
    runSearch(pageIndex, pageSize);
  };

  const handleExportData = () => {
    const sort = sorting[0];
    exportMutation.mutate({
      filter: searchParams,
      sortBy: sort?.id,
      sortDirection: sort?.desc ? 'desc' : 'asc'
    });
  };

  const handleSearchClick = () => {
    if (searchParams.seedlotNumber) {
      const padded = padSeedlotNumber(searchParams.seedlotNumber);
      setSearchParams((prev) => ({ ...prev, seedlotNumber: padded }));
    }
    runSearch(0);
  };

  const handleSaveCriteria = () => {
    resetAlert();
    if (hasValidationErrors(validateSearch)) {
      setAlert({
        status: 'error',
        message: VALIDATION_ERROR_MESSAGE
      });
      return;
    }

    savedCriteria.saveCriteria(searchParams);
  };

  const handleSeedlotChange = (value: string) => {
    const isValid = value === '' || /^\d{1,5}$/.test(value);
    setUserEditedSearchParams((prev) => updateSearchParams(prev, 'seedlotNumber', value || null));
    setValidateSearch((prev) => ({
      ...prev,
      seedlotNumber: isValid
        ? initialErrorValue
        : { error: true, errorMessage: errorMessages.seedlotNumber }
    }));
  };

  const handleRequestIdChange = (raw: string) => {
    const value = raw.toUpperCase();
    const isValid = value === '' || REQUEST_ID_PATTERN.test(value);
    setUserEditedSearchParams((prev) => updateSearchParams(prev, 'requestId', value || null));
    setValidateSearch((prev) => ({
      ...prev,
      requestId: isValid
        ? initialErrorValue
        : { error: true, errorMessage: errorMessages.requestId }
    }));
  };

  const handleRequestYearChange = (value: string) => {
    const parsed = value === '' ? null : parseInt(value, 10);
    setUserEditedSearchParams((prev) => updateSearchParams(
      prev,
      'requestYear',
      parsed === null || Number.isNaN(parsed) ? null : parsed
    ));
    setValidateSearch((prev) => ({
      ...prev,
      requestYear: validateRequestYear(value)
    }));
  };

  const handleClearFilters = () => {
    markUserEdited();
    setSearchParams(defaultSearchParams);
    setValidateSearch(iniCspSearchValidation);
    setClientInputsResetKey((prev) => prev + 1);
    resetAlert();
  };

  const resetToDefault = (key: keyof CspRequestSearchRequest) => {
    setUserEditedSearchParams((prev) => updateSearchParams(prev, key, defaultSearchParams[key]));
    if (key === 'requestTypes' || key === 'requestStatuses') {
      setValidateSearch((prev) => ({ ...prev, [key]: initialErrorValue }));
    }
    const clientPrefix = ['extractory', 'requestAgency'].find((p) => key.startsWith(p));
    if (clientPrefix) {
      // Removing the agency removes its location too; their validation goes with them.
      const isLocation = key.endsWith('LocationCode');
      if (!isLocation) {
        setUserEditedSearchParams((prev) => updateSearchParams(prev, `${clientPrefix}LocationCode` as keyof CspRequestSearchRequest, null));
      }
      setValidateSearch((prev) => ({
        ...prev,
        [`${clientPrefix}Location`]: initialErrorValue,
        ...(isLocation ? {} : { [`${clientPrefix}Client`]: initialErrorValue })
      }));
      setClientInputsResetKey((prev) => prev + 1);
    }
  };

  const formatTagValue = (key: keyof CspRequestSearchRequest): string => {
    const value = searchParams[key];
    if (key === 'requestTypes') {
      return (value as string[]).map((code) => requestTypeLabels[code] ?? code).join(', ');
    }
    if (key === 'requestStatuses') {
      return (value as string[]).map((code) => requestStatusLabels[code] ?? code).join(', ');
    }
    if (key === 'priority') return value === 'priority' ? 'Priority requests' : 'Non-priority requests';
    if (key === 'dates') return value === 'PLANNED' ? 'Planned complete' : 'Actual complete';
    if (key === 'perOwner') return 'One line per original owner';
    if (DATE_KEYS.has(key)) return formatDateCell(value as string);
    return String(value);
  };

  const isDefault = (key: keyof CspRequestSearchRequest) => {
    const value = searchParams[key];
    const defaultValue = defaultSearchParams[key];
    if (Array.isArray(value) || Array.isArray(defaultValue)) {
      return sameList(value as string[], defaultValue as string[]);
    }
    return value === defaultValue;
  };

  const filterTags: SearchFilterTag[] = ADV_FILTER_KEYS
    .filter((key) => searchParams[key] != null && !isDefault(key))
    .filter((key) => !(key === 'dates' && searchParams.perOwner))
    .map((key) => ({
      key,
      label: ADV_FILTER_LABELS[key] ?? key,
      value: formatTagValue(key),
      onClose: () => resetToDefault(key)
    }));

  const hasSearchCriteria = (Object.keys({ ...searchParams, ...defaultSearchParams }) as Array<
    keyof CspRequestSearchRequest
  >).some((key) => !isDefault(key));

  const validationErrors = hasValidationErrors(validateSearch);

  const loadErrors = [
    savedCriteria.loadError,
    vegCodeQuery.error ? `Failed to load species: ${getErrorMessage(vegCodeQuery.error)}` : undefined
  ].filter((message): message is string => !!message);

  return (
    <div className="consep-search-content csp-request-search-content">
      <FlexGrid>
        <Row className="consep-search-breadcrumb">
          <Column>
            <Breadcrumbs crumbs={cspRequestSearchCrumbs} />
          </Column>
        </Row>
        <Row>
          <PageTitle title="Cone and seed processing requests" />
        </Row>
        <form
          noValidate
          onSubmit={(e) => {
            e.preventDefault();
            if (!validationErrors) {
              handleSearchClick();
            }
          }}
        >
          <Row className="filter-toggle-row">
            <Column>
              <Button
                type="button"
                kind="ghost"
                size="sm"
                aria-expanded={showFilters}
                aria-controls="csp-request-filters"
                onClick={toggleFilters}
              >
                {showFilters ? 'Hide filters' : 'Show filters'}
              </Button>
            </Column>
          </Row>

          {showFilters && (
            <Row id="csp-request-filters" className="consep-search-filters csp-request-search-filters">
              <Column className="filters-row">
                <TextInput
                  id="csp-seedlot-input"
                  className="seedlot-input"
                  labelText="Seedlot #"
                  autoComplete="off"
                  value={toInputValue(searchParams.seedlotNumber)}
                  onChange={(e: ChangeEvent<HTMLInputElement>) => handleSeedlotChange(e.target.value)}
                  invalid={validateSearch.seedlotNumber.error}
                  invalidText={validateSearch.seedlotNumber.errorMessage}
                />
                <TextInput
                  id="csp-request-id-input"
                  className="request-id-input"
                  labelText="Request ID"
                  autoComplete="off"
                  value={toInputValue(searchParams.requestId)}
                  helperText={searchParams.requestId ? 'All other criteria are ignored' : undefined}
                  onChange={(e: ChangeEvent<HTMLInputElement>) => handleRequestIdChange(e.target.value)}
                  invalid={validateSearch.requestId.error}
                  invalidText={validateSearch.requestId.errorMessage}
                />
                <ComboBox
                  id="csp-species-input"
                  className="species-input"
                  titleText="Species"
                  items={vegCodeQuery.data ?? []}
                  onChange={(e: ComboBoxEvent) => {
                    setUserEditedSearchParams((prev) => updateSearchParams(prev, 'species', e.selectedItem?.code ?? null));
                  }}
                  selectedItem={vegCodeQuery.data?.find(
                    (o) => o.code === searchParams.species
                  ) ?? null}
                />
                <TextInput
                  id="csp-request-year-input"
                  className="request-year-input"
                  labelText="Request year"
                  type="number"
                  autoComplete="off"
                  value={toInputValue(searchParams.requestYear)}
                  onChange={(e: ChangeEvent<HTMLInputElement>) => handleRequestYearChange(e.target.value)}
                  invalid={validateSearch.requestYear.error}
                  invalidText={validateSearch.requestYear.errorMessage}
                />
                <div className="filters-row-buttons">
                  <Button
                    ref={advSearchRef}
                    size="md"
                    kind="tertiary"
                    renderIcon={Filter}
                    aria-expanded={openAdvSearch}
                    onClick={() => setOpenAdvSearch((prev) => !prev)}
                  >
                    More filters
                  </Button>
                  <Button
                    type="submit"
                    renderIcon={Search}
                    iconDescription="Search requests"
                    size="md"
                    disabled={validationErrors}
                  >
                    Search requests
                  </Button>
                </div>
              </Column>
              {openAdvSearch && (
                <AdvancedFilters
                  searchParams={searchParams}
                  setSearchParams={setUserEditedSearchParams}
                  validateSearch={validateSearch}
                  setValidateSearch={setValidateSearch}
                  onClose={() => setOpenAdvSearch(false)}
                  anchorRef={advSearchRef}
                  onSaveCriteria={handleSaveCriteria}
                  isSavingCriteria={savedCriteria.isSavingCriteria}
                  onClearFilters={handleClearFilters}
                  clientInputsResetKey={clientInputsResetKey}
                />
              )}
            </Row>
          )}
          <SearchFilterTags
            tags={filterTags}
            hasSearchCriteria={hasSearchCriteria}
            onClearFilters={handleClearFilters}
          />
        </form>
      </FlexGrid>
      <FlexGrid>
        <Row>
          {validationErrors ? (
            <Column>
              <InlineNotification
                lowContrast
                kind="error"
                subtitle={VALIDATION_ERROR_MESSAGE}
              />
            </Column>
          ) : null}
        </Row>
        <Row>
          <Column>
            {loadErrors.map((message) => (
              <InlineNotification
                key={message}
                lowContrast
                kind="error"
                subtitle={message}
              />
            ))}
            {alert?.message && (
              <InlineNotification
                lowContrast
                kind={alert.status}
                subtitle={alert?.message}
                onCloseButtonClick={() => setAlert(null)}
              />
            )}
          </Column>
        </Row>
      </FlexGrid>
      {hasSearched ? (
        <CspRequestTable
          data={searchResults}
          isLoading={searchMutation.isPending}
          paginationInfo={paginationInfo}
          sorting={sorting}
          onPageChange={handlePageChange}
          onExportData={handleExportData}
          onSortingChange={handleSortingChange}
        />
      ) : (
        <SearchTablePlaceholder
          description={(
            <>
              Search by seedlot, request ID, species or request year,
              <br />
              or narrow the default request types and statuses under &quot;More filters&quot;.
            </>
          )}
        />
      )}
    </div>
  );
};

export default CspRequestSearch;
