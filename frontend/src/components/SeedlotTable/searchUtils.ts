import MultiOptionsObj from '../../types/MultiOptionsObject';
import { SearchFilterGroup, SearchRequest } from '../../types/SearchTypes';
import { SeedlotDisplayType } from '../../types/SeedlotType';

/** Wait this long after the last keystroke before searching. */
export const SEARCH_DEBOUNCE_MS = 350;

/** Shorter text only searches when the user presses Enter (it can't use the trigram index). */
export const MIN_SEARCH_LENGTH = 3;

/** Extra words are ignored: keeps the request well inside the server's 50-criteria limit. */
export const MAX_SEARCH_WORDS = 8;

/** The server rejects IN lists longer than this. */
const MAX_IN_VALUES = 1000;

export type SortDirection = 'NONE' | 'ASC' | 'DESC';

/** Table column -> sortable field on POST /api/seedlots/search. */
export const SortFieldByColumn: Record<keyof SeedlotDisplayType, string> = {
  seedlotNumber: 'seedlotNumber',
  seedlotClass: 'geneticClass',
  seedlotSpecies: 'species',
  seedlotStatus: 'statusDescription',
  entryUserId: 'declaredUserId',
  entryTimestamp: 'declaredAt',
  applicantAgency: 'applicantClientNumber',
  locationCode: 'locationCode',
  createdAt: 'createdAt',
  lastUpdatedAt: 'updatedAt',
  approvedAt: 'approvedAt'
};

/** Lower-cased, trimmed, single-spaced: two inputs that search the same thing look the same. */
export const normalizeSearch = (text: string): string => text.trim().replace(/\s+/g, ' ').toLowerCase();

/** Distinct words of a normalized search, capped at {@link MAX_SEARCH_WORDS}. */
export const searchWords = (text: string): string[] => {
  const normalized = normalizeSearch(text);
  if (!normalized) return [];
  return Array.from(new Set(normalized.split(' '))).slice(0, MAX_SEARCH_WORDS);
};

/** Codes of the species whose code or name contains the word. */
const matchingSpeciesCodes = (word: string, vegCodes: MultiOptionsObj[]): string[] => vegCodes
  .filter((veg) => veg.code.toLowerCase().includes(word)
    || (veg.description ?? '').toLowerCase().includes(word))
  .map((veg) => veg.code)
  .slice(0, MAX_IN_VALUES);

/**
 * Turns the search box text into a filter: every word must match (AND), and a word
 * matches when it appears in
 *   - `q`: seedlot number, species code, status code, class label, client number,
 *     location code or declared user (a generated column on the server), or
 *   - `statusDescription`: the status as displayed ("Pending"), or
 *   - a species name: translated here into `species IN (codes)`, because species
 *     names live in Oracle and the server cannot search them.
 *
 * Agency names and dates are not searchable.
 */
export const searchBoxFilter = (
  text: string,
  vegCodes: MultiOptionsObj[]
): SearchFilterGroup[] => searchWords(text).map((word) => {
  const codes = matchingSpeciesCodes(word, vegCodes);
  return {
    logic: 'OR',
    criteria: [
      { field: 'q', operator: 'CONTAINS', values: [word] },
      { field: 'statusDescription', operator: 'CONTAINS', values: [word] },
      ...(codes.length ? [{ field: 'species', operator: 'IN' as const, values: codes }] : [])
    ]
  };
});

type SeedlotSearchParams = {
  search: string,
  vegCodes: MultiOptionsObj[],
  /** The selected client for non-admins; undefined for TSC admins (they see every seedlot). */
  clientId?: string,
  sortColumn: keyof SeedlotDisplayType | null,
  sortDirection: SortDirection,
  page: number,
  size: number
};

/**
 * Builds the request for POST /api/seedlots/search. With no sort the server's default
 * (last updated, newest first) applies, matching the old screens.
 */
export const buildSeedlotSearchRequest = ({
  search, vegCodes, clientId, sortColumn, sortDirection, page, size
}: SeedlotSearchParams): SearchRequest => {
  const groups = searchBoxFilter(search, vegCodes);
  const criteria = clientId
    ? [{ field: 'applicantClientNumber', operator: 'EQ' as const, values: [clientId] }]
    : [];

  const request: SearchRequest = { page, size };
  if (criteria.length || groups.length) {
    request.filter = {
      logic: 'AND',
      ...(criteria.length ? { criteria } : {}),
      ...(groups.length ? { groups } : {})
    };
  }
  if (sortColumn && sortDirection !== 'NONE') {
    request.sort = [{ field: SortFieldByColumn[sortColumn], direction: sortDirection }];
  }
  return request;
};
