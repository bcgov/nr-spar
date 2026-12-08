import React from 'react';
import { SeedlotDisplayType } from '../../types/SeedlotType';
import { SortDirection } from './searchUtils';

export interface TableProps {
  userId: string,
  isTscAdmin?: boolean
  isSortable?: boolean
  showSearch?: boolean
  showPagination?: boolean
  defaultPageSize?: number
}

export interface SeedlotDataTableProps {
  seedlotData: SeedlotDisplayType[],
  navigate: Function,
  isSortable: boolean,
  showSearch: boolean,
  showPagination: boolean,
  tablePagination: React.JSX.Element,
  isTscAdmin?: boolean,
  /** Server-side sort; the table only reports clicks. */
  sortColumn: keyof SeedlotDisplayType | null,
  sortDirection: SortDirection,
  onSort: (column: keyof SeedlotDisplayType) => void,
  /** Server-side search: the box's text, typing, and Enter (search now, even if short). */
  searchValue: string,
  onSearchChange: (text: string) => void,
  onSearchSubmit: (text: string) => void,
  /** A newer page or search is loading; the rows shown are the previous result. */
  isSearching?: boolean,
  /** The latest page or search failed: show an error row with a retry in place of the rows. */
  searchFailed?: boolean,
  onRetry?: () => void
}

export type HeaderObj = {
  id: keyof SeedlotDisplayType,
  label: string
};
