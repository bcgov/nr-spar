import React, {
  ChangeEvent,
  useRef,
  useState,
  useEffect
} from 'react';
import axios from 'axios';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  FlexGrid,
  Row,
  Column,
  DatePicker,
  DatePickerInput,
  Button,
  TextInput,
  InlineNotification,
  FilterableMultiSelect,
  Tag
} from '@carbon/react';
import { Search, Filter } from '@carbon/icons-react';
// eslint-disable-next-line import-x/no-unresolved
import { mkConfig, generateCsv, download } from 'export-to-csv';

import Breadcrumbs from '../../../../components/Breadcrumbs';
import PageTitle from '../../../../components/PageTitle';
import {
  searchErrorMessage,
  searchTestingActivities
} from '../../../../api-service/consep/searchTestingActivitiesAPI';
import { getTestTypeCodes, getActivityIds } from '../../../../api-service/consep/testCodesAPI';
import { getSearchCriteria, setSearchCriteria } from '../../../../api-service/consep/searchCriteriaAPI';
import type {
  TestingSearchResponseType,
  PaginatedTestingSearchResponseType,
  PaginationInfoType,
  TestCodeType,
  ActivityIdType
} from '../../../../types/consep/TestingSearchType';
import TestListTable from './TestListTable';
import TablePlaceholder from './TablePlaceholder';
import AdvancedFilters from './AdvancedFilter';
import {
  DATE_FORMAT,
  testSearchCrumbs,
  iniActSearchValidation,
  errorMessages,
  dateField,
  formatExportData,
  columnVisibilityLocalStorageKey,
  ADV_FILTER_KEYS,
  ADV_FILTER_LABELS,
  ADV_FILTER_STATUS_MAPS,
  initialErrorValue,
  isFamilyLot,
  TESTING_ACTIVITIES_SEARCH_PAGE_ID,
  hasValidationErrors
} from './constants';
import { THREE_HALF_HOURS, THREE_HOURS } from '../../../../config/TimeUnits';
import {
  ActivitySearchRequest,
  ActivitySearchValidation,
  Sorting,
  ExportMutationVariables,
  VisibilityConfig
} from './definitions';
import './styles.scss';

const csvConfig = mkConfig({
  fieldSeparator: ',',
  decimalSeparator: '.',
  useKeysAsHeaders: true,
  filename: `Testing_Activity_Search_${new Date().toISOString().split('T')[0]}`
});
const MAX_LOT_NUMBERS = 5;
const VALIDATION_ERROR_MESSAGE = 'Errors must be fixed before searching or saving search criteria.';
const toDate = (value?: string) => (value ? new Date(`${value}T00:00:00`) : undefined);
const parseLotInput = (input: string) => input.split(/[\s,]+/).filter(Boolean);
type SaveCriteriaMutationVariables = {
  criteria: ActivitySearchRequest;
  showSuccessAlert?: boolean;
};

const getErrorMessage = (error: unknown) => {
  if (axios.isAxiosError(error)) {
    const responseData = error.response?.data as { message?: unknown } | undefined;
    if (typeof responseData?.message === 'string' && responseData.message) {
      return responseData.message;
    }
  }

  if (error instanceof Error && error.message) {
    return error.message;
  }

  if (typeof error === 'string' && error) {
    return error;
  }

  return 'Unknown error';
};

const TestSearch = () => {
  const [hasSearched, setHasSearched] = useState(false);
  const [searchParams, setSearchParams] = useState<ActivitySearchRequest>({});
  const [sorting, setSorting] = useState<Sorting[]>([]);
  const [lotInput, setLotInput] = useState('');
  const [validateSearch, setValidateSearch] = useState<ActivitySearchValidation>(
    iniActSearchValidation
  );
  const [openAdvSearch, setOpenAdvSearch] = useState(false);
  const advSearchRef = useRef<HTMLButtonElement>(null);
  const [showFilterTags, setShowFilterTags] = useState(true);
  const [searchResults, setSearchResults] = useState<TestingSearchResponseType[]>([]);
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

  // Track which date picker needs refocus after auto-filling today's date via shortcut
  const [pendingDatePickerFocus, setPendingDatePickerFocus] = useState<'start' | 'end' | null>(null);

  const [multiSelectResetKeys, setMultiSelectResetKeys] = useState(
    { testTypes: 0, activityIds: 0 }
  );

  const [showFilters, setShowFilters] = useState(true);

  const toggleFilters = () => {
    setShowFilters((visible) => !visible);
    setOpenAdvSearch(false);
  };

  useEffect(() => {
    // Refocus input after state updates to reopen calendar picker with the correct month
    if (pendingDatePickerFocus) {
      const inputElement = document.getElementById(
        `withdrawal-${pendingDatePickerFocus}-date-input`
      ) as HTMLInputElement;
      if (inputElement) {
        inputElement.focus();
        setPendingDatePickerFocus(null);
      }
    }
  }, [searchParams.seedWithdrawalStartDate,
  searchParams.seedWithdrawalEndDate,
    pendingDatePickerFocus]);

  const resetAlert = () => {
    if (alert) {
      setAlert(null);
    }
  };

  const padSeedlotNumber = (value: string): string => {
    if (/^f/i.test(value)) {
      return value;
    }

    // Seedlot must be numeric
    if (!/^\d+$/.test(value)) {
      return value;
    }

    return value.padStart(5, '0');
  };

  const getPaddedLotNumbers = () => parseLotInput(lotInput).map(padSeedlotNumber);

  const normalizeTestTypes = (testTypes: string[]) => testTypes.map((testType: string) => {
    const value = (testType ?? '').toLowerCase();
    if (value === 'sa') return 'GSA';
    if (value === 'se') return 'GSE';
    return testType;
  });

  const buildSearchCriteria = (paddedLotNumbers = getPaddedLotNumbers()) => ({
    ...searchParams,
    lotNumbers: paddedLotNumbers.length > 0 ? paddedLotNumbers : undefined,
    ...(searchParams.testTypes?.length
      ? { testTypes: normalizeTestTypes(searchParams.testTypes) }
      : {})
  });

  const searchMutation = useMutation({
    mutationFn: ({
      filter,
      page = 0,
      size = 100,
      sortBy,
      sortDirection
    }: {
      filter: ActivitySearchRequest;
      page?: number;
      size?: number;
      sortBy?: string;
      sortDirection?: 'asc' | 'desc';
    }) => searchTestingActivities(filter, sortBy, sortDirection, false, size, page),
    onMutate: () => {
      resetAlert();
      setHasSearched(true);
    },
    onSuccess: (data: PaginatedTestingSearchResponseType) => {
      setSearchResults(data.content);
      setPaginationInfo({
        totalElements: data.totalElements,
        totalPages: data.totalPages,
        pageNumber: data.pageNumber,
        pageSize: data.pageSize
      });
      if (data.missingLotNumbers && data.missingLotNumbers.length > 0) {
        setAlert({
          status: 'warning',
          message: `The following lot numbers were not found: ${data.missingLotNumbers.join(
            ', '
          )}. Please check the lot numbers and try again.`
        });
      }
    },
    onError: (error: unknown) => {
      let errorMessage = 'Search failed.';
      const detail = searchErrorMessage(error);
      if (detail) {
        errorMessage = `Search failed with the error: ${detail}`;
      } else if (typeof error === 'string') {
        errorMessage = `Search failed with the error: ${error}`;
      }
      setAlert({
        status: 'error',
        message: errorMessage
      });
    }
  });

  const exportMutation = useMutation({
    mutationFn: (
      { filter, sortBy, sortDirection }: ExportMutationVariables
    ) => searchTestingActivities(filter, sortBy, sortDirection, true, 0, 0),

    onSuccess: (data: PaginatedTestingSearchResponseType) => {
      const visibilityConfig: VisibilityConfig = JSON.parse(
        localStorage.getItem(columnVisibilityLocalStorageKey) || '{}'
      );

      const isVisible = (key: string) => visibilityConfig[key] !== false;

      const formattedContent = data.content.map((row: TestingSearchResponseType) => {
        const out: Record<string, string | number | null> = {};
        (
          Object.entries(formatExportData) as Array<
            [
              keyof typeof formatExportData,
              (typeof formatExportData)[keyof typeof formatExportData]
            ]
          >
        ).forEach(([key, cfg]) => {
          if (!isVisible(String(key))) return;
          out[cfg.header] = cfg.value(row);
        });
        return out;
      });

      const csv = generateCsv(csvConfig)(formattedContent);
      download(csvConfig)(csv);
    },
    onError: (error: unknown) => {
      const message = searchErrorMessage(error) ?? 'Unknown error';
      setAlert({
        status: 'error',
        message: `Failed to export data: ${message}`
      });
    }
  });

  const handleSortingChange = (newSorting: Sorting[]) => {
    setSorting(newSorting);

    const sort = newSorting[0];
    searchMutation.mutate({
      filter: buildSearchCriteria(),
      page: paginationInfo.pageNumber,
      size: paginationInfo.pageSize,
      sortBy: sort?.id,
      sortDirection: sort?.desc ? 'desc' : 'asc'
    });
  };

  const handleExportData = () => {
    const sort = sorting[0];
    exportMutation.mutate({
      filter: buildSearchCriteria(),
      sortBy: sort?.id,
      sortDirection: sort?.desc ? 'desc' : 'asc'
    });
  };

  const savedCriteriaHydratedRef = useRef(false);
  const hasUserEditedRef = useRef(false);
  const multiSelectHydratedRef = useRef({ testTypes: false, activityIds: false });

  const savedCriteriaQuery = useQuery({
    queryKey: ['search-criteria', TESTING_ACTIVITIES_SEARCH_PAGE_ID],
    queryFn: () => getSearchCriteria(TESTING_ACTIVITIES_SEARCH_PAGE_ID),
    staleTime: 0,
    retry: false,
    refetchOnWindowFocus: false
  });

  const testTypeQuery = useQuery({
    queryKey: ['test-type-codes'],
    queryFn: getTestTypeCodes,
    staleTime: THREE_HOURS, // data is fresh for 3 hours
    gcTime: THREE_HALF_HOURS, // data is cached 3.5 hours then deleted
    select: (data: TestCodeType[]) => data?.map((testCode) => testCode.code) ?? []
  });

  const activityIdQuery = useQuery({
    queryKey: ['activity-ids'],
    queryFn: () => getActivityIds(),
    staleTime: THREE_HOURS,
    gcTime: THREE_HALF_HOURS,
    select: (data: ActivityIdType[]) => data?.map((activity) => activity.standardActivityId) ?? []
  });

  useEffect(() => {
    if (savedCriteriaHydratedRef.current) return;
    if (!savedCriteriaQuery.isSuccess) return;

    // Mark hydration as complete on the first successful response, even if the
    // payload is empty, so a later refetch (e.g. on reconnect) does not re-run
    // hydration after the user has started editing.
    savedCriteriaHydratedRef.current = true;
    if (hasUserEditedRef.current) return;

    const saved = savedCriteriaQuery.data?.criteriaJson as ActivitySearchRequest | undefined;
    if (!saved || Object.keys(saved).length === 0) return;

    setSearchParams(saved);

    if (Array.isArray(saved.lotNumbers) && saved.lotNumbers.length > 0) {
      setLotInput(saved.lotNumbers.slice(0, MAX_LOT_NUMBERS).join(', '));
    }
    // Multi-selects are remounted in the effects below, once their option
    // lists are loaded — otherwise FilterableMultiSelect's initialSelectedItems
    // would resolve against an empty items array.
  }, [savedCriteriaQuery.isSuccess, savedCriteriaQuery.data]);

  useEffect(() => {
    if (multiSelectHydratedRef.current.testTypes) return;
    if (!savedCriteriaHydratedRef.current) return;
    if (!testTypeQuery.isSuccess) return;
    if (!searchParams.testTypes?.length) return;

    multiSelectHydratedRef.current.testTypes = true;
    setMultiSelectResetKeys((prev) => ({ ...prev, testTypes: prev.testTypes + 1 }));
  }, [testTypeQuery.isSuccess, searchParams.testTypes]);

  useEffect(() => {
    if (multiSelectHydratedRef.current.activityIds) return;
    if (!savedCriteriaHydratedRef.current) return;
    if (!activityIdQuery.isSuccess) return;
    if (!searchParams.activityIds?.length) return;

    multiSelectHydratedRef.current.activityIds = true;
    setMultiSelectResetKeys((prev) => ({ ...prev, activityIds: prev.activityIds + 1 }));
  }, [activityIdQuery.isSuccess, searchParams.activityIds]);

  useEffect(() => {
    if (savedCriteriaQuery.error) {
      const message = getErrorMessage(savedCriteriaQuery.error);
      setAlert({
        status: 'error',
        message: `Failed to load saved search criteria: ${message}`
      });
    }
  }, [savedCriteriaQuery.error]);

  const saveCriteriaMutation = useMutation({
    mutationFn: ({ criteria }: SaveCriteriaMutationVariables) => (
      setSearchCriteria(
        TESTING_ACTIVITIES_SEARCH_PAGE_ID,
        criteria as Record<string, unknown>
      )
    ),
    onSuccess: (_data: unknown, variables: SaveCriteriaMutationVariables) => {
      if (variables.showSuccessAlert) {
        setAlert({
          status: 'success',
          message: 'Search criteria saved.'
        });
      }
    },
    onError: (error: unknown) => {
      const message = getErrorMessage(error);
      setAlert({
        status: 'error',
        message: `Failed to save search criteria: ${message}`
      });
    }
  });

  useEffect(() => {
    if (testTypeQuery.error) {
      setAlert({
        status: 'error',
        message: `Failed to load test types: ${testTypeQuery.error?.message}`
      });
    }
    if (activityIdQuery.error) {
      setAlert({
        status: 'error',
        message: `Failed to load activity IDs: ${activityIdQuery.error?.message}`
      });
    }
  }, [testTypeQuery.error, activityIdQuery.error]);

  const testTypeItems = React.useMemo(
    () => (
      testTypeQuery.data
        ? testTypeQuery.data.map((type: string) => ({
          id: type,
          text: type
        }))
        : []
    ),
    [testTypeQuery.data]
  );

  const activityIdItems = React.useMemo(
    () => (activityIdQuery.data ? activityIdQuery.data.map((id) => ({ id, text: id })) : []),
    [activityIdQuery.data]
  );

  const handlePageChange = (pageIndex: number, pageSize: number) => {
    const sort = sorting[0];
    searchMutation.mutate(
      {
        filter: buildSearchCriteria(),
        page: pageIndex,
        size: pageSize,
        sortBy: sort?.id,
        sortDirection: sort?.desc ? 'desc' : 'asc'
      },
      {
        onSuccess: (data: PaginatedTestingSearchResponseType) => {
          setSearchResults(data.content);
          setPaginationInfo({
            totalElements: data.totalElements,
            totalPages: data.totalPages,
            pageNumber: data.pageNumber,
            pageSize: data.pageSize
          });
        }
      }
    );
  };

  const handleConflictReload = async () => {
    const sort = sorting[0];
    await searchMutation.mutateAsync({
      filter: buildSearchCriteria(),
      page: paginationInfo.pageNumber,
      size: paginationInfo.pageSize,
      sortBy: sort?.id,
      sortDirection: sort?.desc ? 'desc' : 'asc'
    });
  };

  const updateSearchParams = <K extends keyof ActivitySearchRequest>(
    prev: ActivitySearchRequest,
    key: K,
    value: ActivitySearchRequest[K] | null
  ) => {
    const updated = { ...prev };

    if (value != null) {
      updated[key] = value;
    } else {
      delete updated[key];
    }

    return updated;
  };

  const markUserEdited = () => {
    hasUserEditedRef.current = true;
  };

  const setUserEditedSearchParams: React.Dispatch<React.SetStateAction<ActivitySearchRequest>> = (
    value
  ) => {
    markUserEdited();
    setSearchParams(value);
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

    saveCriteriaMutation.mutate({
      criteria: buildSearchCriteria(),
      showSuccessAlert: true
    });
  };

  const validateLotNumbers = (lots: string[]) => {
    const normalizeLot = (lot: string) => {
      const trimmed = lot.trim();
      if (!trimmed) return '';
      const upper = trimmed.toUpperCase();
      return /^F/i.test(upper) ? upper : padSeedlotNumber(upper);
    };

    const normalizedLots = lots.map(normalizeLot);
    const duplicates = new Set<string>();

    // Find duplicates
    normalizedLots.forEach((lot, index) => {
      if (lot && normalizedLots.indexOf(lot) !== index) {
        duplicates.add(lot);
      }
    });

    return lots.map((lot, index) => {
      if (index >= MAX_LOT_NUMBERS) {
        return { error: true, errorMessage: errorMessages.lotMax };
      }

      const normalizedLot = normalizeLot(lot);

      // Check for duplicates
      if (duplicates.has(normalizedLot)) {
        return {
          error: true,
          errorMessage: errorMessages.lotDuplicate
        };
      }

      const isFamily = isFamilyLot(lot);
      const limit = isFamily ? 13 : 5;
      return lot.length > limit
        ? {
          error: true,
          errorMessage: isFamily ? errorMessages.familyLotMaxChar : errorMessages.lotMaxChar
        }
        : { error: false, errorMessage: '' };
    });
  };

  const handleLotInputChange = (value: string) => {
    markUserEdited();
    // Allow only alphanumeric characters, separated by commas or spaces
    const sanitizedValue = value.replace(/[^a-zA-Z0-9,\s]/g, '');
    setLotInput(sanitizedValue);

    const lots = parseLotInput(sanitizedValue);

    setSearchParams((prev) => updateSearchParams(prev, 'lotNumbers', lots.length > 0 ? lots : null));

    setValidateSearch((prev) => ({
      ...prev,
      lotNumbers: validateLotNumbers(lots)
    }));
    resetAlert();
  };

  const handleMultiSelectChanges = (
    searchField: keyof ActivitySearchRequest,
    data: string[] | null
  ) => {
    markUserEdited();
    setSearchParams(
      (prev) => updateSearchParams(prev, searchField, data && data.length > 0 ? data : null)
    );
    resetAlert();
  };

  const handleGermTrayIdChange = (e: ChangeEvent<HTMLInputElement>) => {
    markUserEdited();
    const { value } = e.target;
    const parsed = value === '' ? undefined : parseInt(value, 10);

    let error = false;
    let errorMessage = '';

    if (parsed && parsed >= 100000) {
      error = true;
      errorMessage = errorMessages.germTrayMax;
    }

    setSearchParams((prev) => updateSearchParams(prev, 'germinatorTrayId', Number.isNaN(parsed) ? undefined : parsed));
    setValidateSearch((prev) => ({
      ...prev,
      germinatorTray: {
        error,
        errorMessage
      }
    }));
    resetAlert();
  };

  const handleWithdrawalDateChange = (dates: Date[], type: 'start' | 'end') => {
    markUserEdited();
    const raw = dates?.[0];
    const value = raw instanceof Date ? raw.toISOString().slice(0, 10) : null;

    setSearchParams((prev) => {
      const currentEnd = prev.seedWithdrawalEndDate;

      const updatedParams = { ...prev };

      if (type === 'start') {
        if (value) {
          updatedParams.seedWithdrawalStartDate = value;

          // Reset end date if it is smaller than the new start date
          if (currentEnd && value > currentEnd) {
            delete updatedParams.seedWithdrawalEndDate;
          }
        } else {
          delete updatedParams.seedWithdrawalStartDate;
        }
      }

      if (type === 'end') {
        if (value) {
          updatedParams.seedWithdrawalEndDate = value;
        } else {
          delete updatedParams.seedWithdrawalEndDate;
        }
      }

      return updatedParams;
    });

    resetAlert();
  };

  // prevent user from typing '-'
  // & allow ctrl/cmd + ';' to auto-fill today's date in date inputs
  const handleDatePicker = (
    e: React.KeyboardEvent<HTMLInputElement>,
    type: 'start' | 'end'
  ) => {
    if (e.key === '-') {
      e.preventDefault();
    }
    if ((e.ctrlKey || e.metaKey) && e.key === ';') {
      e.preventDefault();
      const inputElement = e.currentTarget;
      inputElement.blur();
      handleWithdrawalDateChange([dateField.todayDate], type);
      setPendingDatePickerFocus(type);
    }
  };

  const formatTagValue = (
    key: keyof ActivitySearchRequest,
    value: boolean | number | string | string[]
  ): string => {
    if (Array.isArray(value)) {
      return value.join(', ');
    }

    if (typeof value === 'boolean') {
      return value ? 'Yes' : 'No';
    }

    if (typeof value === 'number') {
      return ADV_FILTER_STATUS_MAPS[key]?.[value] ?? String(value);
    }

    return value;
  };

  const primaryFilterTags = [
    ...(searchParams.testTypes ?? []).map((val) => ({
      field: 'testTypes' as const,
      label: 'Test type',
      value: val
    })),
    ...(searchParams.activityIds ?? []).map((val) => ({
      field: 'activityIds' as const,
      label: 'Activity',
      value: val
    }))
  ];

  const handlePrimaryTagClose = (
    field: 'testTypes' | 'activityIds',
    valueToRemove: string
  ) => {
    markUserEdited();
    setSearchParams((prev) => {
      const currentValues = prev[field];
      if (!currentValues) return prev;
      const remaining = currentValues.filter((v) => v !== valueToRemove);
      return updateSearchParams(prev, field, remaining.length > 0 ? remaining : null);
    });
    setMultiSelectResetKeys((prev) => ({
      ...prev,
      [field]: prev[field] + 1
    }));
    resetAlert();
  };

  const advancedFilterTags = ADV_FILTER_KEYS.flatMap((key) => {
    const value = searchParams[key];
    if (value == null) return [];

    return [
      {
        key,
        label: ADV_FILTER_LABELS[key],
        value: formatTagValue(key, value)
      }
    ];
  });

  const firstLotError = validateSearch.lotNumbers.find((lot) => lot.error);
  const hasFilterTags = primaryFilterTags.length > 0 || advancedFilterTags.length > 0;
  const hasSearchCriteria = Object.keys(searchParams).length > 0;

  const handleClearFilters = () => {
    markUserEdited();
    setSearchParams({});
    setLotInput('');
    setShowFilterTags(true);
    setValidateSearch(iniActSearchValidation);
    setMultiSelectResetKeys((prev) => ({
      testTypes: prev.testTypes + 1,
      activityIds: prev.activityIds + 1
    }));
    resetAlert();
  };

  const toggleAdvSearch = () => setOpenAdvSearch((prev) => !prev);

  const handleSearchClick = () => {
    if (Object.keys(searchParams).length === 0) {
      setAlert({
        status: 'error',
        message: 'At least one criteria must be entered to start the search'
      });
      return;
    }

    const paddedLotNumbers = getPaddedLotNumbers();

    if (paddedLotNumbers.length > 0) {
      setLotInput(paddedLotNumbers.join(', '));
      setSearchParams((prev) => ({
        ...prev,
        lotNumbers: paddedLotNumbers.length > 0 ? paddedLotNumbers : undefined
      }));
    }

    const searchParamsToSend = buildSearchCriteria(paddedLotNumbers);

    searchMutation.mutate({ filter: searchParamsToSend });
  };

  return (
    <div className="consep-test-search-content">
      <FlexGrid className="consep-test-search-content">
        <Row className="consep-test-search-breadcrumb">
          <Column>
            <Breadcrumbs crumbs={testSearchCrumbs} />
          </Column>
        </Row>
        <Row className="consep-test-search-title">
          <PageTitle title="Testing activities" />
        </Row>
        <form
          noValidate
          onSubmit={(e) => {
            e.preventDefault();
            if (!hasValidationErrors(validateSearch)) {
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
                aria-controls="testing-activity-filters"
                onClick={toggleFilters}
              >
                {showFilters ? 'Hide filters' : 'Show filters'}
              </Button>
            </Column>
          </Row>

          {showFilters && (
            <Row id="testing-activity-filters" className="consep-test-search-filters">
              <Column className="filters-row">
                <TextInput
                  id="lot-input"
                  className="lot-input"
                  labelText="Lot #"
                  placeholder="Up to 5 lots, separated by comma"
                  autoComplete="off"
                  value={lotInput}
                  onChange={(e: ChangeEvent<HTMLInputElement>) => {
                    handleLotInputChange(e.target.value);
                  }}
                  invalid={firstLotError?.error}
                  invalidText={firstLotError?.errorMessage}
                />
                <FilterableMultiSelect
                  key={`test-type-${multiSelectResetKeys.testTypes}`}
                  id="test-type-input"
                  className="test-type-input"
                  titleText="Test type"
                  items={testTypeItems}
                  initialSelectedItems={testTypeItems.filter(
                    (item: { id: string }) => searchParams.testTypes?.includes(item.id)
                  )}
                  itemToString={(item: { id: string; text: string } | null) => (item ? item.text : '')}
                  onChange={(event: { selectedItems: Array<{ id: string }> }) => {
                    handleMultiSelectChanges('testTypes', event.selectedItems.map((it: { id: string }) => it.id));
                  }}
                  selectionFeedback="top-after-reopen"
                />
                <FilterableMultiSelect
                  key={`activity-type-${multiSelectResetKeys.activityIds}`}
                  id="activity-type-input"
                  className="activity-type-input"
                  titleText="Choose activity"
                  items={activityIdItems}
                  initialSelectedItems={activityIdItems.filter(
                    (item: { id: string }) => searchParams.activityIds?.includes(item.id)
                  )}
                  itemToString={(item: { id: string; text: string } | null) => (item ? item.text : '')}
                  onChange={(event: { selectedItems: Array<{ id: string }> }) => {
                    handleMultiSelectChanges('activityIds', event.selectedItems.map((it: { id: string }) => it.id));
                  }}
                  selectionFeedback="top-after-reopen"
                />
                <TextInput
                  id="germ-tray-input"
                  className="germ-tray-input"
                  labelText="Germ tray ID"
                  type="number"
                  onChange={(e: ChangeEvent<HTMLInputElement>) => {
                    handleGermTrayIdChange(e);
                  }}
                  value={searchParams.germinatorTrayId ?? ''}
                  invalid={validateSearch.germinatorTray.error}
                  invalidText={validateSearch.germinatorTray.errorMessage}
                />
                <DatePicker
                  datePickerType="single"
                  className="withdrawal-date-input"
                  dateFormat={DATE_FORMAT}
                  onChange={(dates: Date[]) => {
                    handleWithdrawalDateChange(dates, 'start');
                  }}
                  minDate={dateField.minStartDate}
                  maxDate={dateField.todayDate}
                  value={
                    searchParams.seedWithdrawalStartDate
                      && searchParams.seedWithdrawalStartDate
                      !== dateField.minStartDate.toISOString().slice(0, 10)
                      ? toDate(searchParams.seedWithdrawalStartDate)
                      : undefined
                  }
                  style={{ minWidth: '9rem' }}
                >
                  <DatePickerInput
                    id="withdrawal-start-date-input"
                    labelText="Withdrawal start"
                    autoComplete="off"
                    placeholder={dateField.placeholderText}
                    helperText={dateField.helperText}
                    onKeyDown={(e: React.KeyboardEvent<HTMLInputElement>) => handleDatePicker(e, 'start')}
                  />
                </DatePicker>
                <DatePicker
                  datePickerType="single"
                  className="withdrawal-date-input"
                  dateFormat={DATE_FORMAT}
                  onChange={(dates: Date[]) => {
                    handleWithdrawalDateChange(dates, 'end');
                  }}
                  minDate={searchParams.seedWithdrawalStartDate || dateField.minStartDate}
                  maxDate={dateField.maxEndDate}
                  value={
                    searchParams.seedWithdrawalEndDate
                      !== dateField.maxEndDate.toISOString().slice(0, 10)
                      ? toDate(searchParams.seedWithdrawalEndDate)
                      : undefined
                  }
                  style={{ minWidth: '9rem' }}
                >
                  <DatePickerInput
                    id="withdrawal-end-date-input"
                    labelText="Withdrawal end"
                    autoComplete="off"
                    placeholder={dateField.placeholderText}
                    helperText={dateField.helperText}
                    onKeyDown={(e: React.KeyboardEvent<HTMLInputElement>) => handleDatePicker(e, 'end')}
                  />
                </DatePicker>
                <div className="filters-row-buttons">
                  <Button
                    ref={advSearchRef}
                    size="md"
                    kind="tertiary"
                    renderIcon={Filter}
                    aria-expanded={openAdvSearch}
                    onClick={toggleAdvSearch}
                  >
                    More filters
                  </Button>
                  <Button
                    type="submit"
                    renderIcon={Search}
                    iconDescription="Search activity"
                    size="md"
                    disabled={hasValidationErrors(validateSearch)}
                  >
                    Search activity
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
                  isSavingCriteria={saveCriteriaMutation.isPending}
                />
              )}
            </Row>
          )}
          <Row className="consep-test-search-advanced-filter-tags">
            <Column>
              {showFilterTags && primaryFilterTags.map((tag) => (
                <Tag
                  key={`${tag.field}-${tag.value}`}
                  type="blue"
                  filter
                  onClose={() => handlePrimaryTagClose(tag.field, tag.value)}
                >
                  {tag.label}
                  {': '}
                  {tag.value}
                </Tag>
              ))}
              {showFilterTags && advancedFilterTags.map((tag) => (
                <Tag
                  key={String(tag.key)}
                  type="blue"
                  filter
                  onClose={() => {
                    markUserEdited();
                    setSearchParams((prev) => {
                      const updated = { ...prev };
                      delete updated[tag.key];
                      return updated;
                    });
                    // Reset validation for requestId, requestYear, orchardId
                    if (['requestId', 'requestYear', 'orchardId'].includes(tag.key)) {
                      setValidateSearch((prev) => ({
                        ...prev,
                        [tag.key]: initialErrorValue
                      }));
                    }
                  }}
                >
                  {tag.label}
                  {': '}
                  {tag.value}
                </Tag>
              ))}
              {(hasSearchCriteria || !showFilterTags) && (
                <span className="filter-tags-actions">
                  {hasSearchCriteria && (
                    <Button kind="ghost" size="sm" onClick={handleClearFilters}>
                      Clear filters
                    </Button>
                  )}
                  {(hasFilterTags || !showFilterTags) && (
                    <Button
                      kind="ghost"
                      size="sm"
                      onClick={() => setShowFilterTags((prev) => !prev)}
                    >
                      {showFilterTags ? 'Hide filters' : 'Show filters'}
                    </Button>
                  )}
                </span>
              )}
            </Column>
          </Row>
        </form>
      </FlexGrid>
      <FlexGrid>
        <Row className="consep-test-search-alert">
          {hasValidationErrors(validateSearch) ? (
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
        <TestListTable
          data={searchResults}
          onAddActivitySuccess={(newActivity) => {
            setSearchResults((prev) => [newActivity, ...prev]);
            setPaginationInfo((prev) => ({
              ...prev,
              totalElements: prev.totalElements + 1
            }));
          }}
          isLoading={searchMutation.isPending}
          paginationInfo={paginationInfo}
          sorting={sorting}
          onPageChange={handlePageChange}
          onExportData={handleExportData}
          onSortingChange={handleSortingChange}
          onConflictReload={handleConflictReload}
        />
      ) : (
        <TablePlaceholder />
      )}
    </div>
  );
};

export default TestSearch;
