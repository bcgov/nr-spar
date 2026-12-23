import React, {
  useEffect, useMemo, useRef, useState
} from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import { type MRT_RowSelectionState } from 'material-react-table';
import {
  FlexGrid, Row, Column, Button, TextInput, InlineNotification, FilterableMultiSelect, Tag
} from '@carbon/react';
import * as Icons from '@carbon/icons-react';

import { mkConfig, generateCsv, download } from 'export-to-csv';

import Breadcrumbs from '../../../../../components/Breadcrumbs';
import PageTitle from '../../../../../components/PageTitle';
import GenericTable from '../../../../../components/GenericTable';
import EmptySection from '../../../../../components/EmptySection';
import ShowHideColumnControl from '../../TestSearch/ToolbarControls/ShowHideColumnControl';
import { searchGerminatorTrays } from '../../../../../api-service/consep/germinatorTrayAPI';
import { searchErrorMessage } from '../../../../../api-service/consep/searchTestingActivitiesAPI';
import { getSearchCriteria, setSearchCriteria } from '../../../../../api-service/consep/searchCriteriaAPI';
import { getTestTypeCodes, getActivityIds } from '../../../../../api-service/consep/testCodesAPI';
import type { TestCodeType, ActivityIdType } from '../../../../../types/consep/TestingSearchType';
import type {
  GermTraySearchRequest,
  GermTraySearchResultType
} from '../../../../../types/consep/GerminatorTrayType';
import { THREE_HALF_HOURS, THREE_HOURS } from '../../../../../config/TimeUnits';
import AdvancedFilter from './AdvancedFilter';
import DateInput from './DateInput';
import {
  GERM_TRAY_SEARCH_PAGE_ID,
  GERM_TRAY_COLUMNS_PAGE_ID,
  TRAY_ID_BOXES,
  MAX_TRAY_ID,
  LOT_PATTERN,
  REQUEST_ID_PATTERN,
  FILTER_LABELS,
  germTraySearchCrumbs,
  germTrayColumns,
  dateRangeErrors,
  maintainTrayLink,
  toExportRows
} from './constants';
import '../../TestSearch/styles.scss';
import '../../TestSearch/TablePlaceholder/styles.scss';
import './styles.scss';

type Alert = { status: 'error' | 'info' | 'success' | 'warning'; message: string } | null;
type MultiItem = { id: string; text: string };

const EMPTY_TRAY_IDS = Array<string>(TRAY_ID_BOXES).fill('');
const OPEN_SEARCH_MESSAGE = 'At least one criteria must be entered to start the search';
const FIX_ERRORS_MESSAGE = 'Errors must be fixed before searching or saving search criteria.';

/** Drops empty values so `{}` means "no criteria" both here and when saved. */
const compact = (criteria: GermTraySearchRequest): GermTraySearchRequest => Object.fromEntries(
  Object.entries(criteria).filter(([, value]) => (
    Array.isArray(value) ? value.length > 0 : value != null && value !== ''
  ))
) as GermTraySearchRequest;

const trayIdError = (value: string) => {
  if (!value) return undefined;
  const id = Number(value);
  return Number.isInteger(id) && id > 0 && id <= MAX_TRAY_ID ? undefined : `1 to ${MAX_TRAY_ID}`;
};

const toItems = (codes: string[] = []): MultiItem[] => codes.map((code) => ({ id: code, text: code }));

const GermTraySearch = () => {
  const navigate = useNavigate();
  const [criteria, setCriteria] = useState<GermTraySearchRequest>({});
  const [trayIdInputs, setTrayIdInputs] = useState<string[]>(EMPTY_TRAY_IDS);
  const [submitted, setSubmitted] = useState(false);
  const [openAdvanced, setOpenAdvanced] = useState(false);
  const [showFilterTags, setShowFilterTags] = useState(true);
  const [resetKey, setResetKey] = useState(0);
  const [alert, setAlert] = useState<Alert>(null);
  const [results, setResults] = useState<GermTraySearchResultType[] | null>(null);
  const [rowSelection, setRowSelection] = useState<MRT_RowSelectionState>({});
  const [columnVisibility, setColumnVisibility] = useState<Record<string, boolean>>({});
  const advancedRef = useRef<HTMLButtonElement>(null);
  const userEditedRef = useRef(false);

  const setField = <K extends keyof GermTraySearchRequest>(
    key: K,
    value?: GermTraySearchRequest[K]
  ) => {
    userEditedRef.current = true;
    setCriteria((prev) => compact({ ...prev, [key]: value }));
    setAlert(null);
  };

  /* ----- Dropdown lists ----- */
  const testTypeQuery = useQuery({
    queryKey: ['test-type-codes'],
    queryFn: getTestTypeCodes,
    staleTime: THREE_HOURS,
    gcTime: THREE_HALF_HOURS,
    // shortcut: germ test types are told apart by their G prefix; use a germ-only codes API if one is added.
    select: (data: TestCodeType[]) => data?.map((code) => code.code).filter((code) => code.startsWith('G')) ?? []
  });
  const activityIdQuery = useQuery({
    queryKey: ['activity-ids'],
    queryFn: () => getActivityIds(),
    staleTime: THREE_HOURS,
    gcTime: THREE_HALF_HOURS,
    select: (data: ActivityIdType[]) => data?.map((activity) => activity.standardActivityId) ?? []
  });
  const testTypeItems = useMemo(() => toItems(testTypeQuery.data), [testTypeQuery.data]);
  const activityItems = useMemo(() => toItems(activityIdQuery.data), [activityIdQuery.data]);

  /* ----- Saved criteria and column choices ----- */
  const savedCriteriaQuery = useQuery({
    queryKey: ['search-criteria', GERM_TRAY_SEARCH_PAGE_ID],
    queryFn: () => getSearchCriteria(GERM_TRAY_SEARCH_PAGE_ID),
    staleTime: 0,
    retry: false,
    refetchOnWindowFocus: false
  });
  const savedColumnsQuery = useQuery({
    queryKey: ['search-criteria', GERM_TRAY_COLUMNS_PAGE_ID],
    queryFn: () => getSearchCriteria(GERM_TRAY_COLUMNS_PAGE_ID),
    staleTime: 0,
    retry: false,
    refetchOnWindowFocus: false
  });

  useEffect(() => {
    // Saved criteria fill an untouched screen only, and only once.
    if (!savedCriteriaQuery.isSuccess || userEditedRef.current) return;
    userEditedRef.current = true;
    const saved = compact((savedCriteriaQuery.data?.criteriaJson ?? {}) as GermTraySearchRequest);
    setCriteria(saved);
    setTrayIdInputs(EMPTY_TRAY_IDS.map((_, i) => String(saved.germinatorTrayIds?.[i] ?? '')));
    setResetKey((key) => key + 1);
  }, [savedCriteriaQuery.isSuccess, savedCriteriaQuery.data]);

  useEffect(() => {
    if (savedColumnsQuery.isSuccess) {
      setColumnVisibility((savedColumnsQuery.data?.criteriaJson ?? {}) as Record<string, boolean>);
    }
  }, [savedColumnsQuery.isSuccess, savedColumnsQuery.data]);

  useEffect(() => {
    const error = savedCriteriaQuery.error ?? savedColumnsQuery.error
      ?? testTypeQuery.error ?? activityIdQuery.error;
    if (error) setAlert({ status: 'error', message: `Failed to load the page: ${error.message}` });
  }, [savedCriteriaQuery.error, savedColumnsQuery.error, testTypeQuery.error, activityIdQuery.error]);

  /* ----- Validation ----- */
  const trayIdErrors = trayIdInputs.map(trayIdError);
  const lotError = criteria.seedlotOrFamilyLot && !LOT_PATTERN.test(criteria.seedlotOrFamilyLot)
    ? 'Enter a 5-digit seedlot number or a family lot' : undefined;
  const requestIdError = criteria.requestIdOrItem && !REQUEST_ID_PATTERN.test(criteria.requestIdOrItem)
    ? 'Request ID is 11 characters, a request item 12' : undefined;
  const rangeErrors = dateRangeErrors(criteria);
  // Half-entered date pairs are only flagged once a search is attempted.
  const shownRangeErrors = submitted ? rangeErrors : {};
  const hasErrors = trayIdErrors.some(Boolean) || !!lotError || !!requestIdError
    || Object.keys(rangeErrors).length > 0;

  /* ----- Search, save, export ----- */
  const searchMutation = useMutation({
    mutationFn: searchGerminatorTrays,
    onSuccess: (data) => {
      setResults(data);
      setRowSelection({});
    },
    onError: (error: unknown) => {
      const detail = searchErrorMessage(error);
      setAlert({ status: 'error', message: detail ? `Search failed with the error: ${detail}` : 'Search failed.' });
    }
  });

  const saveCriteriaMutation = useMutation({
    mutationFn: (toSave: GermTraySearchRequest) => setSearchCriteria(
      GERM_TRAY_SEARCH_PAGE_ID,
      toSave as Record<string, unknown>
    )
  });

  const saveColumnsMutation = useMutation({
    mutationFn: (visibility: Record<string, boolean>) => setSearchCriteria(
      GERM_TRAY_COLUMNS_PAGE_ID,
      visibility
    ),
    onError: (error: Error) => setAlert({ status: 'error', message: `Failed to save the columns: ${error.message}` })
  });

  /** Checks the screen; returns false (and says why) when a search cannot run. */
  const canSearch = () => {
    setSubmitted(true);
    if (hasErrors) {
      setAlert({ status: 'error', message: FIX_ERRORS_MESSAGE });
      return false;
    }
    if (Object.keys(criteria).length === 0) {
      setAlert({ status: 'error', message: OPEN_SEARCH_MESSAGE });
      return false;
    }
    return true;
  };

  const runSearch = () => {
    setAlert(null);
    if (!canSearch()) return;
    setOpenAdvanced(false);
    searchMutation.mutate(criteria);
  };

  const saveAndSearch = async () => {
    setAlert(null);
    setSubmitted(true);
    if (hasErrors) {
      setAlert({ status: 'error', message: FIX_ERRORS_MESSAGE });
      return;
    }
    try {
      // An empty screen is saved too: that is how saved criteria are cleared.
      await saveCriteriaMutation.mutateAsync(criteria);
    } catch (error) {
      setAlert({ status: 'error', message: `Failed to save search criteria: ${(error as Error).message}` });
      return;
    }
    if (Object.keys(criteria).length === 0) {
      setAlert({ status: 'success', message: 'Saved search criteria cleared.' });
      return;
    }
    setAlert({ status: 'success', message: 'Search criteria saved.' });
    setOpenAdvanced(false);
    searchMutation.mutate(criteria);
  };

  const handleTrayIdChange = (index: number, value: string) => {
    const inputs = trayIdInputs.map((old, i) => (i === index ? value.replace(/\D/g, '') : old));
    setTrayIdInputs(inputs);
    const ids = inputs.filter((v) => v && !trayIdError(v)).map(Number);
    setField('germinatorTrayIds', [...new Set(ids)]);
  };

  const clearFilters = () => {
    userEditedRef.current = true;
    setCriteria({});
    setTrayIdInputs(EMPTY_TRAY_IDS);
    setSubmitted(false);
    setResetKey((key) => key + 1);
    setAlert(null);
  };

  const removeTag = (key: keyof GermTraySearchRequest) => {
    if (key === 'germinatorTrayIds') setTrayIdInputs(EMPTY_TRAY_IDS);
    setField(key, undefined);
    setResetKey((k) => k + 1);
  };

  const selectedRows = useMemo(
    () => (results ?? []).filter((_, index) => rowSelection[index]),
    [results, rowSelection]
  );

  const exportData = () => {
    // Selected rows when there are any, otherwise every result; visible columns only.
    const rows = selectedRows.length > 0 ? selectedRows : results ?? [];
    const csvConfig = mkConfig({
      useKeysAsHeaders: true,
      filename: `Germination_Tray_Search_${new Date().toISOString().split('T')[0]}`
    });
    download(csvConfig)(generateCsv(csvConfig)(toExportRows(rows, columnVisibility)));
  };

  const filterTags = (Object.keys(FILTER_LABELS) as (keyof GermTraySearchRequest)[])
    .filter((key) => criteria[key] !== undefined)
    .map((key) => {
      const value = criteria[key];
      return { key, text: `${FILTER_LABELS[key]}: ${Array.isArray(value) ? value.join(', ') : value}` };
    });

  const multiSelect = (
    key: 'testTypes' | 'activityIds',
    id: string,
    label: string,
    items: MultiItem[]
  ) => (
    <FilterableMultiSelect
      // Remounts when the saved criteria or the list arrive, so the initial selection resolves.
      key={`${id}-${resetKey}-${items.length}`}
      id={id}
      className="test-type-input"
      titleText={label}
      items={items}
      initialSelectedItems={items.filter((item) => criteria[key]?.includes(item.id))}
      itemToString={(item: MultiItem | null) => (item ? item.text : '')}
      onChange={({ selectedItems }: { selectedItems: MultiItem[] }) => (
        setField(key, selectedItems.map((item) => item.id))
      )}
      selectionFeedback="top-after-reopen"
    />
  );

  return (
    <div className="consep-test-search-content germ-tray-search">
      <FlexGrid className="consep-test-search-content">
        <Row className="consep-test-search-breadcrumb">
          <Column>
            <Breadcrumbs crumbs={germTraySearchCrumbs} />
          </Column>
        </Row>
        <Row className="consep-test-search-title">
          <PageTitle title="Germination tray search" />
        </Row>
        <form
          noValidate
          onSubmit={(e) => {
            e.preventDefault();
            runSearch();
          }}
        >
          <Row className="consep-test-search-filters">
            <Column className="filters-row">
              <fieldset className="germ-tray-id-inputs">
                <legend className="bx--label">Germinator tray ID</legend>
                {trayIdInputs.map((value, index) => (
                  <TextInput
                    // eslint-disable-next-line react/no-array-index-key
                    key={index}
                    id={`germ-tray-id-${index + 1}`}
                    labelText={`Germinator tray ID ${index + 1}`}
                    hideLabel
                    inputMode="numeric"
                    autoComplete="off"
                    value={value}
                    invalid={!!trayIdErrors[index]}
                    invalidText={trayIdErrors[index]}
                    onChange={(e: React.ChangeEvent<HTMLInputElement>) => (
                      handleTrayIdChange(index, e.target.value)
                    )}
                  />
                ))}
              </fieldset>
              {multiSelect('testTypes', 'germ-tray-test-type-input', 'Test type', testTypeItems)}
              {multiSelect('activityIds', 'germ-tray-activity-input', 'Activity type', activityItems)}
              <TextInput
                id="germ-tray-lot-input"
                className="germ-tray-lot-input"
                labelText="Lot #"
                autoComplete="off"
                value={criteria.seedlotOrFamilyLot ?? ''}
                invalid={!!lotError}
                invalidText={lotError}
                onChange={(e: React.ChangeEvent<HTMLInputElement>) => (
                  setField('seedlotOrFamilyLot', e.target.value.trim().toUpperCase() || undefined)
                )}
              />
              <DateInput
                id="germ-tray-entry-from"
                label="Germinator entry from"
                value={criteria.germinatorEntryFrom}
                invalid={!!shownRangeErrors.germinatorEntry}
                onChange={(value) => setField('germinatorEntryFrom', value)}
              />
              <DateInput
                id="germ-tray-entry-to"
                label="Germinator entry to"
                value={criteria.germinatorEntryTo}
                minDate={criteria.germinatorEntryFrom}
                invalid={!!shownRangeErrors.germinatorEntry}
                onChange={(value) => setField('germinatorEntryTo', value)}
              />
              <div className="filters-row-buttons">
                <Button
                  ref={advancedRef}
                  size="md"
                  kind="tertiary"
                  renderIcon={Icons.Filter}
                  aria-expanded={openAdvanced}
                  onClick={() => setOpenAdvanced((open) => !open)}
                >
                  More filters
                </Button>
                <Button type="submit" size="md" renderIcon={Icons.Search}>
                  Search germ tray
                </Button>
              </div>
            </Column>
            {openAdvanced && (
              <AdvancedFilter
                criteria={criteria}
                setField={setField}
                rangeErrors={shownRangeErrors}
                requestIdError={requestIdError}
                onSaveAndSearch={saveAndSearch}
                isSaving={saveCriteriaMutation.isPending}
                onClose={() => setOpenAdvanced(false)}
                anchorRef={advancedRef}
              />
            )}
          </Row>
          <Row className="consep-test-search-advanced-filter-tags">
            <Column>
              {showFilterTags && filterTags.map((tag) => (
                <Tag key={tag.key} type="blue" filter onClose={() => removeTag(tag.key)}>
                  {tag.text}
                </Tag>
              ))}
              {(filterTags.length > 0 || !showFilterTags) && (
                <span className="filter-tags-actions">
                  {filterTags.length > 0 && (
                    <Button kind="ghost" size="sm" onClick={clearFilters}>Clear filters</Button>
                  )}
                  <Button kind="ghost" size="sm" onClick={() => setShowFilterTags((shown) => !shown)}>
                    {showFilterTags ? 'Hide filters' : 'Show filters'}
                  </Button>
                </span>
              )}
            </Column>
          </Row>
        </form>
      </FlexGrid>
      <FlexGrid>
        {[...Object.values(shownRangeErrors), alert?.message].filter(Boolean).length > 0 && (
          <Row>
            <Column>
              {Object.values(shownRangeErrors).map((message) => (
                <InlineNotification key={message} lowContrast kind="error" subtitle={message} hideCloseButton />
              ))}
              {alert && (
                <InlineNotification
                  lowContrast
                  kind={alert.status}
                  subtitle={alert.message}
                  onCloseButtonClick={() => setAlert(null)}
                />
              )}
            </Column>
          </Row>
        )}
      </FlexGrid>
      {/* The table waits for the saved columns: they only apply when it mounts. */}
      {results && !savedColumnsQuery.isPending ? (
        <div className="concep-test-search-table-container">
          <Row className="concep-test-search-table">
            <GenericTable
              columns={germTrayColumns}
              data={results}
              isLoading={searchMutation.isPending}
              enablePagination
              enableSorting
              enableRowSelection
              rowSelection={rowSelection}
              onRowSelectionChange={setRowSelection}
              enableColumnResizing
              enableStickyHeader
              enableEditing={false}
              hideToolbar={false}
              initialState={{
                columnVisibility,
                pagination: { pageIndex: 0, pageSize: 50 },
                columnSizing: { 'mrt-row-select': 30 }
              }}
              renderTopToolbarCustomActions={() => (
                <div className="concep-test-search-table-title">{`Results: ${results.length}`}</div>
              )}
              renderToolbarInternalActions={({ table }) => (
                <Column>
                  <Button
                    kind="tertiary"
                    size="md"
                    className="concep-test-search-table-toolbar-button"
                    disabled={selectedRows.length === 0}
                    onClick={() => navigate(maintainTrayLink(selectedRows.map((row) => row.germinatorTrayId)))}
                  >
                    Open trays
                  </Button>
                  <ShowHideColumnControl
                    table={table}
                    onColumnVisibilityChange={(visibility) => {
                      setColumnVisibility(visibility);
                      saveColumnsMutation.mutate(visibility);
                    }}
                  />
                  <Button
                    kind="primary"
                    size="md"
                    className="concep-test-search-table-toolbar-button"
                    disabled={results.length === 0}
                    onClick={exportData}
                  >
                    Export data
                    <Icons.DocumentExport size={16} className="concep-test-search-table-toolbar-button-icon" />
                  </Button>
                </Column>
              )}
            />
          </Row>
        </div>
      ) : (
        <div className="concep-test-search-table-placehoder">
          <EmptySection
            pictogram="Summit"
            title="Nothing to show yet!"
            description={(
              <>
                At least one criteria must be entered to start the search:
                <br />
                Germinator tray ID, test type, activity type, lot #, germinator entry
                {' '}
                or any criteria under filters
              </>
            )}
          />
        </div>
      )}
    </div>
  );
};

export default GermTraySearch;
