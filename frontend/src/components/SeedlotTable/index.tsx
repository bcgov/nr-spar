import React, {
  useContext, useEffect, useRef, useState
} from 'react';
import { useNavigate } from 'react-router-dom';

import { DataTableSkeleton, Pagination } from '@carbon/react';
import { keepPreviousData, useQuery } from '@tanstack/react-query';

import EmptySection from '../EmptySection';
import AuthContext from '../../contexts/AuthContext';
import getVegCodes from '../../api-service/vegetationCodeAPI';
import { searchSeedlots } from '../../api-service/seedlotAPI';
import { THREE_HALF_HOURS, THREE_HOURS } from '../../config/TimeUnits';
import { searchResultToDisplayObj } from '../../utils/SeedlotUtils';
import { SeedlotDisplayType } from '../../types/SeedlotType';
import PaginationChangeType from '../../types/PaginationChangeType';
import { getMultiOptList } from '../../utils/MultiOptionsUtils';

import { TableText, PageSizesConfig } from './constants';
import { TableProps } from './definitions';
import {
  MIN_SEARCH_LENGTH, SEARCH_DEBOUNCE_MS, SortDirection,
  buildSeedlotSearchRequest, normalizeSearch
} from './searchUtils';
import SeedlotDataTable from './Table';

import './styles.scss';

/**
 * Seedlot list shared by My Seedlots, Review Seedlots and the dashboard. Searching,
 * sorting and paging all happen on the server (POST /api/seedlots/search).
 */
const SeedlotTable = (
  {
    userId,
    isTscAdmin,
    isSortable,
    showSearch,
    showPagination,
    defaultPageSize
  }: TableProps
) => {
  const navigate = useNavigate();

  const { selectedClientRoles } = useContext(AuthContext);

  const [currPageNumber, setCurrPageNumber] = useState<number>(0);
  const [currPageSize, setCurrPageSize] = useState<number>(defaultPageSize ?? 10);
  const [sortColumn, setSortColumn] = useState<keyof SeedlotDisplayType | null>(null);
  const [sortDirection, setSortDirection] = useState<SortDirection>('NONE');
  // What is in the box, and what was last sent to the server.
  const [searchInput, setSearchInput] = useState<string>('');
  const [appliedSearch, setAppliedSearch] = useState<string>('');

  // A ref, so a debounce timer started on an earlier render compares against the latest value.
  const appliedSearchRef = useRef<string>('');
  const debounceTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  const cancelPendingSearch = () => {
    if (debounceTimer.current) {
      clearTimeout(debounceTimer.current);
      debounceTimer.current = null;
    }
  };

  /** Sends the search now (Enter, or when typing pauses); a new search starts at page 1. */
  const applySearch = (text: string) => {
    cancelPendingSearch();
    const normalized = normalizeSearch(text);
    if (normalized !== appliedSearchRef.current) {
      appliedSearchRef.current = normalized;
      setAppliedSearch(normalized);
      setCurrPageNumber(0);
    }
  };

  /**
   * Search once typing pauses. Clearing the box applies at once; text shorter than
   * MIN_SEARCH_LENGTH waits for Enter.
   */
  const handleSearchChange = (text: string) => {
    setSearchInput(text);
    cancelPendingSearch();
    const normalized = normalizeSearch(text);
    if (!normalized) {
      applySearch('');
    } else if (normalized.length >= MIN_SEARCH_LENGTH) {
      debounceTimer.current = setTimeout(() => applySearch(normalized), SEARCH_DEBOUNCE_MS);
    }
  };

  // Drop a pending search if the table goes away.
  useEffect(() => cancelPendingSearch, []);

  const vegCodeQuery = useQuery({
    queryKey: ['vegetation-codes'],
    queryFn: getVegCodes,
    select: (data) => getMultiOptList(data, true, true),
    staleTime: THREE_HOURS, // will not refetch for 3 hours
    gcTime: THREE_HALF_HOURS // data is cached 3.5 hours then deleted
  });

  const clientId = isTscAdmin ? undefined : selectedClientRoles?.clientId;

  const searchQuery = useQuery({
    queryKey: [
      'seedlots',
      'search',
      {
        clientId: clientId ?? null,
        search: appliedSearch,
        sortColumn,
        sortDirection,
        page: currPageNumber,
        size: currPageSize
      }
    ],
    queryFn: ({ signal }) => searchSeedlots(
      buildSeedlotSearchRequest({
        search: appliedSearch,
        vegCodes: vegCodeQuery.data ?? [],
        clientId,
        sortColumn,
        sortDirection,
        page: currPageNumber,
        size: currPageSize
      }),
      signal
    ),
    enabled: userId.length > 0
      && vegCodeQuery.isSuccess
      && (isTscAdmin || !!clientId),
    // Keep showing the current rows while the next search loads.
    placeholderData: keepPreviousData,
    refetchOnMount: 'always'
  });

  // Once a search has succeeded, later failures keep the table (and search box) on screen.
  const [hasLoaded, setHasLoaded] = useState<boolean>(false);
  if (searchQuery.isSuccess && !hasLoaded) setHasLoaded(true);

  const seedlotData: SeedlotDisplayType[] = (searchQuery.data?.content ?? [])
    .map((row) => searchResultToDisplayObj(row, vegCodeQuery.data ?? []));

  const handleSort = (column: keyof SeedlotDisplayType) => {
    let newDirection: SortDirection = 'NONE';
    if (sortColumn !== column || sortDirection === 'NONE') {
      newDirection = 'ASC';
    } else if (sortDirection === 'ASC') {
      newDirection = 'DESC';
    }
    setSortColumn(column);
    setSortDirection(newDirection);
    setCurrPageNumber(0);
  };

  const handlePagination = (paginationObj: PaginationChangeType) => {
    setCurrPageNumber(paginationObj.page - 1); // index starts at 0 on java.
    setCurrPageSize(paginationObj.pageSize);
  };

  const tablePagination = () => (
    <Pagination
      className={`general-data-table-pagination ${isTscAdmin ? 'tsc-admin-background' : ''}`}
      page={currPageNumber + 1}
      pageSize={currPageSize}
      pageSizes={PageSizesConfig}
      itemsPerPageText=""
      totalItems={searchQuery.data?.page.totalElements ?? 0}
      onChange={
        (paginationObj: PaginationChangeType) => {
          handlePagination(paginationObj);
        }
      }
    />
  );

  /**
   * Full-page error only when nothing has loaded yet. A later failed page or search
   * shows an error row in the table instead, so the user can change the search or retry.
   */
  if (vegCodeQuery.isError || (searchQuery.isError && !hasLoaded)) {
    return (
      <div className="empty-recent-seedlots">
        <EmptySection
          icon={TableText.errorIcon}
          title={TableText.errorTitle}
          description={
            (
              <>
                {`${TableText.errorDescription}.`}
                <br />
                {searchQuery.isError ? `Seedlot Request: ${searchQuery.error}.` : null}
                <br />
                {vegCodeQuery.isError ? `VegCode Request: ${vegCodeQuery.error}` : null}
              </>
            )
          }
        />
      </div>
    );
  }

  /**
   * Skeleton only for the first load. Later searches keep the table (and the search
   * box, with its focus) on screen while they load.
   */
  if (vegCodeQuery.isPending || (!searchQuery.data && !searchQuery.isError)) {
    return <DataTableSkeleton showToolbar={false} showHeader={false} />;
  }

  /**
   * Nothing to show at all (not just nothing matching the search). Placeholder data is
   * the previous result (e.g. an empty search while the cleared search loads), so it
   * doesn't count.
   */
  if (
    !appliedSearch
    && !searchQuery.isPlaceholderData
    && searchQuery.data?.page.totalElements === 0
  ) {
    return (
      <div className="empty-recent-seedlots">
        <EmptySection
          pictogram={TableText.emptyPictogram}
          title={isTscAdmin ? TableText.admin.emptyTitle : TableText.emptyTitle}
          description={isTscAdmin ? TableText.admin.emptyDescription : TableText.emptyDescription}
        />
      </div>
    );
  }

  return (
    <SeedlotDataTable
      seedlotData={seedlotData}
      navigate={navigate}
      isSortable={isSortable ?? false}
      showSearch={showSearch ?? false}
      showPagination={showPagination ?? false}
      tablePagination={tablePagination()}
      isTscAdmin={isTscAdmin}
      sortColumn={sortColumn}
      sortDirection={sortDirection}
      onSort={handleSort}
      searchValue={searchInput}
      onSearchChange={handleSearchChange}
      onSearchSubmit={applySearch}
      isSearching={searchQuery.isFetching}
      searchFailed={searchQuery.isError}
      onRetry={() => searchQuery.refetch()}
    />
  );
};

export default SeedlotTable;
