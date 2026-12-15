import { describe, expect, it } from 'vitest';
import MultiOptionsObj from '../../types/MultiOptionsObject';
import {
  MAX_SEARCH_WORDS,
  buildSeedlotSearchRequest,
  normalizeSearch,
  searchBoxFilter,
  searchWords
} from '../../components/SeedlotTable/searchUtils';

const vegCodes: MultiOptionsObj[] = [
  { code: 'FDC', description: 'Coastal Douglas-fir', label: 'FDC - Coastal Douglas-fir' },
  { code: 'FDI', description: 'Interior Douglas-fir', label: 'FDI - Interior Douglas-fir' },
  { code: 'PLI', description: 'Lodgepole pine', label: 'PLI - Lodgepole pine' }
];

const base = {
  search: '',
  vegCodes,
  sortColumn: null,
  sortDirection: 'NONE' as const,
  page: 0,
  size: 50
};

describe('seedlot search box helpers', () => {
  it('normalizes case and whitespace', () => {
    expect(normalizeSearch('  FDC   Pending ')).toBe('fdc pending');
    expect(normalizeSearch('   ')).toBe('');
  });

  it('splits into distinct words, capped', () => {
    expect(searchWords('fdc FDC pend')).toEqual(['fdc', 'pend']);
    const many = Array.from({ length: 20 }, (_, i) => `w${i}`).join(' ');
    expect(searchWords(many)).toHaveLength(MAX_SEARCH_WORDS);
    expect(searchWords('')).toEqual([]);
  });

  it('builds one OR group per word over q and the status description', () => {
    const [group] = searchBoxFilter('630', vegCodes);
    expect(group).toEqual({
      logic: 'OR',
      criteria: [
        { field: 'q', operator: 'CONTAINS', values: ['630'] },
        { field: 'statusDescription', operator: 'CONTAINS', values: ['630'] }
      ]
    });
  });

  it('translates species names into species codes', () => {
    const [group] = searchBoxFilter('douglas', vegCodes);
    expect(group.criteria).toContainEqual(
      { field: 'species', operator: 'IN', values: ['FDC', 'FDI'] }
    );
  });

  it('adds no species criterion when no species matches', () => {
    const [group] = searchBoxFilter('63012', vegCodes);
    expect(group.criteria?.map((c) => c.field)).toEqual(['q', 'statusDescription']);
  });
});

describe('buildSeedlotSearchRequest', () => {
  it('sends only paging for a TSC admin with no search or sort', () => {
    expect(buildSeedlotSearchRequest(base)).toEqual({ page: 0, size: 50 });
  });

  it('restricts non-admins to the selected client', () => {
    const request = buildSeedlotSearchRequest({ ...base, clientId: '00012797' });
    expect(request.filter).toEqual({
      logic: 'AND',
      criteria: [{ field: 'applicantClientNumber', operator: 'EQ', values: ['00012797'] }]
    });
  });

  it('ANDs the client filter with one group per word', () => {
    const request = buildSeedlotSearchRequest({
      ...base, clientId: '00012797', search: 'pli pend'
    });
    expect(request.filter?.logic).toBe('AND');
    expect(request.filter?.criteria).toHaveLength(1);
    expect(request.filter?.groups).toHaveLength(2);
  });

  it('maps table columns to server sort fields', () => {
    expect(buildSeedlotSearchRequest({
      ...base, sortColumn: 'seedlotStatus', sortDirection: 'DESC'
    }).sort).toEqual([{ field: 'statusDescription', direction: 'DESC' }]);
    expect(buildSeedlotSearchRequest({
      ...base, sortColumn: 'lastUpdatedAt', sortDirection: 'ASC'
    }).sort).toEqual([{ field: 'updatedAt', direction: 'ASC' }]);
  });

  it('leaves sort to the server default when the column sort is cleared', () => {
    expect(buildSeedlotSearchRequest({
      ...base, sortColumn: 'seedlotNumber', sortDirection: 'NONE'
    }).sort).toBeUndefined();
  });
});
