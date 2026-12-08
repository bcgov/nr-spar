import React from 'react';
import { MemoryRouter } from 'react-router-dom';
import {
  fireEvent, render, screen, waitFor
} from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import {
  beforeEach, describe, expect, it, vi
} from 'vitest';

import SeedlotTable from '../../components/SeedlotTable';
import { TableText } from '../../components/SeedlotTable/constants';
import AuthContext, { AuthContextData } from '../../contexts/AuthContext';
import { searchSeedlots } from '../../api-service/seedlotAPI';
import { SearchRequest } from '../../types/SearchTypes';
import { SeedlotSearchResultType } from '../../types/SeedlotType';

vi.mock('../../api-service/vegetationCodeAPI', () => ({
  default: vi.fn(() => Promise.resolve([
    { code: 'FDI', description: 'Interior Douglas-fir' },
    { code: 'PLI', description: 'Lodgepole pine' }
  ]))
}));

vi.mock('../../api-service/seedlotAPI', () => ({
  searchSeedlots: vi.fn()
}));

const searchMock = vi.mocked(searchSeedlots);

const row: SeedlotSearchResultType = {
  seedlotNumber: '63001',
  statusCode: 'PND',
  statusDescription: 'Pending',
  geneticClassCode: 'A',
  species: 'FDI',
  applicantClientNumber: '00012797',
  applicantLocationCode: '01',
  intendedForCrownLand: true,
  collectionStartDate: null,
  declaredUserId: null,
  declaredAt: null,
  approvedAt: null,
  createdAt: '2026-01-01T10:00:00',
  updatedAt: '2026-05-01T10:00:00'
};

const pageOf = (content: SeedlotSearchResultType[]) => ({
  content,
  page: {
    number: 0, size: 50, totalElements: content.length, totalPages: 1
  }
});

/** The request body of the most recent search call. */
const lastRequest = (): SearchRequest => searchMock.mock.calls.at(-1)![0];

const renderTable = (isTscAdmin = false) => render(
  <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
    <AuthContext.Provider
      value={{
        selectedClientRoles: { clientId: '00012797', roles: [] }
      } as unknown as AuthContextData}
    >
      <MemoryRouter>
        <SeedlotTable
          userId="IDIR\\JDOE"
          isTscAdmin={isTscAdmin}
          isSortable
          showSearch
          showPagination
          defaultPageSize={50}
        />
      </MemoryRouter>
    </AuthContext.Provider>
  </QueryClientProvider>
);

const searchBox = () => screen.getByPlaceholderText(TableText.searchPlaceholder);

describe('SeedlotTable (server-side search, sort and paging)', () => {
  beforeEach(() => {
    searchMock.mockReset();
    searchMock.mockResolvedValue(pageOf([row]));
  });

  it('loads the first page for the selected client and shows the rows', async () => {
    renderTable();

    expect(await screen.findByText('63001')).toBeInTheDocument();
    expect(screen.getByText('A-class')).toBeInTheDocument();
    expect(lastRequest()).toEqual({
      page: 0,
      size: 50,
      filter: {
        logic: 'AND',
        criteria: [{ field: 'applicantClientNumber', operator: 'EQ', values: ['00012797'] }]
      }
    });
  });

  it('does not restrict TSC admins to a client', async () => {
    renderTable(true);

    await screen.findByText('63001');
    expect(lastRequest()).toEqual({ page: 0, size: 50 });
  });

  it('searches once typing pauses', async () => {
    renderTable();
    await screen.findByText('63001');

    fireEvent.change(searchBox(), { target: { value: 'Pending' } });

    await waitFor(() => expect(lastRequest().filter?.groups).toHaveLength(1));
    expect(lastRequest().filter?.groups?.[0].criteria).toContainEqual(
      { field: 'q', operator: 'CONTAINS', values: ['pending'] }
    );
    expect(lastRequest().page).toBe(0);
  });

  it('waits for Enter before searching text shorter than three characters', async () => {
    renderTable();
    await screen.findByText('63001');
    const callsBefore = searchMock.mock.calls.length;

    fireEvent.change(searchBox(), { target: { value: 'sx' } });
    await new Promise((resolve) => { setTimeout(resolve, 500); });
    expect(searchMock.mock.calls.length).toBe(callsBefore);

    fireEvent.keyDown(searchBox(), { key: 'Enter' });
    await waitFor(() => expect(lastRequest().filter?.groups?.[0].criteria).toContainEqual(
      { field: 'q', operator: 'CONTAINS', values: ['sx'] }
    ));
  });

  it('cycles a column through ascending, descending and the server default', async () => {
    renderTable();
    await screen.findByText('63001');
    const header = () => screen.getByText('Seedlot number');

    fireEvent.click(header());
    await waitFor(() => expect(lastRequest().sort)
      .toEqual([{ field: 'seedlotNumber', direction: 'ASC' }]));

    fireEvent.click(header());
    await waitFor(() => expect(lastRequest().sort)
      .toEqual([{ field: 'seedlotNumber', direction: 'DESC' }]));

    fireEvent.click(header());
    await waitFor(() => expect(lastRequest().sort).toBeUndefined());
  });

  it('shows the empty state when the user has no seedlots at all', async () => {
    searchMock.mockResolvedValue(pageOf([]));
    renderTable();

    expect(await screen.findByText(TableText.emptyTitle)).toBeInTheDocument();
  });

  it('keeps the table and shows a no-match row when a search finds nothing', async () => {
    renderTable();
    await screen.findByText('63001');
    searchMock.mockResolvedValue(pageOf([]));

    fireEvent.change(searchBox(), { target: { value: 'zzz' } });

    expect(await screen.findByText(TableText.noSearchMatch)).toBeInTheDocument();
    expect(searchBox()).toBeInTheDocument();
  });

  it('does not show the empty state while a cleared search loads', async () => {
    renderTable();
    await screen.findByText('63001');
    searchMock.mockResolvedValue(pageOf([]));

    fireEvent.change(searchBox(), { target: { value: 'zzz' } });
    await screen.findByText(TableText.noSearchMatch);

    // A new sort, so the unfiltered query for it is not cached.
    fireEvent.click(screen.getByText('Seedlot number'));
    await waitFor(() => expect(lastRequest().sort)
      .toEqual([{ field: 'seedlotNumber', direction: 'ASC' }]));
    await waitFor(() => expect(screen.getByRole('table')).toHaveAttribute('aria-busy', 'false'));

    let resolveCleared: (value: ReturnType<typeof pageOf>) => void = () => {};
    searchMock.mockImplementation(() => new Promise((resolve) => { resolveCleared = resolve; }));

    fireEvent.change(searchBox(), { target: { value: '' } });
    await waitFor(() => expect(lastRequest().filter?.groups).toBeUndefined());

    expect(screen.queryByText(TableText.emptyTitle)).not.toBeInTheDocument();
    expect(searchBox()).toBeInTheDocument();

    resolveCleared(pageOf([row]));
    expect(await screen.findByText('63001')).toBeInTheDocument();
  });

  it('shows a full-page error when the first load fails', async () => {
    searchMock.mockRejectedValue(new Error('boom'));
    renderTable();

    expect(await screen.findByText(TableText.errorTitle)).toBeInTheDocument();
  });

  it('keeps the search box and offers a retry when a later search fails', async () => {
    renderTable();
    await screen.findByText('63001');
    searchMock.mockRejectedValue(new Error('boom'));

    fireEvent.change(searchBox(), { target: { value: 'zzz' } });

    expect(await screen.findByText(TableText.searchError)).toBeInTheDocument();
    expect(screen.queryByText(TableText.errorTitle)).not.toBeInTheDocument();
    expect(searchBox()).toBeInTheDocument();

    searchMock.mockResolvedValue(pageOf([row]));
    fireEvent.click(screen.getByText(TableText.retryLabel));

    expect(await screen.findByText('63001')).toBeInTheDocument();
    expect(screen.queryByText(TableText.searchError)).not.toBeInTheDocument();
  });
});
