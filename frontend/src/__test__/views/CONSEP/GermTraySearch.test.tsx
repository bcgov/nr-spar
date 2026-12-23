import React from 'react';
import {
  render, screen, fireEvent, waitFor
} from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import GermTraySearch from '../../../views/CONSEP/TestingActivities/GerminatorTray/GermTraySearch';
import {
  dateRangeErrors, toExportRows
} from '../../../views/CONSEP/TestingActivities/GerminatorTray/GermTraySearch/constants';

// material-react-table cannot render in jsdom: list the rows and the toolbar instead.
vi.mock('../../../components/GenericTable', () => ({
  default: ({ data, renderToolbarInternalActions }: {
    data: { germinatorTrayId: number }[];
    renderToolbarInternalActions: (p: { table: object }) => React.ReactNode;
  }) => (
    <div>
      <ul>
        {data.map((row) => <li key={row.germinatorTrayId}>{`tray ${row.germinatorTrayId}`}</li>)}
      </ul>
      {renderToolbarInternalActions({ table: {} })}
    </div>
  )
}));
vi.mock('../../../views/CONSEP/TestingActivities/TestSearch/ToolbarControls/ShowHideColumnControl', () => ({
  default: ({ onColumnVisibilityChange }: { onColumnVisibilityChange: (v: object) => void }) => (
    <button type="button" onClick={() => onColumnVisibilityChange({ soakEndDate: false })}>
      hide soak end
    </button>
  )
}));
vi.mock('../../../components/PageTitle', () => ({
  default: ({ title }: { title: string }) => <h1>{title}</h1>
}));
vi.mock('../../../components/Breadcrumbs', () => ({ default: () => null }));

const search = vi.fn();
vi.mock('../../../api-service/consep/germinatorTrayAPI', () => ({
  searchGerminatorTrays: (request: object) => search(request)
}));

let savedCriteria: Record<string, unknown> | null = null;
const putCriteria = vi.fn();
vi.mock('../../../api-service/consep/searchCriteriaAPI', () => ({
  getSearchCriteria: (pageId: string) => Promise.resolve(
    pageId === 'CONSEP_GERM_TRAY_SEARCH' && savedCriteria ? { criteriaJson: savedCriteria } : null
  ),
  setSearchCriteria: (pageId: string, json: object) => putCriteria(pageId, json)
}));
vi.mock('../../../api-service/consep/testCodesAPI', () => ({
  getTestTypeCodes: () => Promise.resolve([{ code: 'G10' }, { code: 'PUR' }]),
  getActivityIds: () => Promise.resolve([{ standardActivityId: 'GER' }]),
  getRequestTypes: () => Promise.resolve([{ code: 'RTS' }])
}));
vi.mock('../../../api-service/vegetationCodeAPI', () => ({
  default: () => Promise.resolve([{ code: 'FDC', description: 'Coastal Douglas-fir' }])
}));

const renderPage = () => render(
  <MemoryRouter>
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <GermTraySearch />
    </QueryClientProvider>
  </MemoryRouter>
);

const searchButton = () => screen.getByRole('button', { name: /Search germ tray/ });

describe('Germination tray search (#2986)', () => {
  beforeEach(() => {
    savedCriteria = null;
    search.mockReset().mockResolvedValue([{ germinatorTrayId: 1311, activityTypeCd: 'G10' }]);
    putCriteria.mockReset().mockResolvedValue({});
  });

  it('refuses an open search', async () => {
    renderPage();
    fireEvent.click(searchButton());
    expect(await screen.findByText('At least one criteria must be entered to start the search')).toBeInTheDocument();
    expect(search).not.toHaveBeenCalled();
  });

  it('searches by tray IDs and lot, then lists the trays', async () => {
    renderPage();
    fireEvent.change(screen.getByLabelText('Germinator tray ID 1'), { target: { value: '1311' } });
    fireEvent.change(screen.getByLabelText('Germinator tray ID 3'), { target: { value: '12a' } });
    fireEvent.change(screen.getByLabelText('Lot #'), { target: { value: ' 30350 ' } });
    fireEvent.click(searchButton());
    await waitFor(() => expect(search).toHaveBeenCalledWith({
      germinatorTrayIds: [1311, 12],
      seedlotOrFamilyLot: '30350'
    }));
    expect(await screen.findByText('tray 1311')).toBeInTheDocument();
  });

  it('blocks an invalid lot number', async () => {
    renderPage();
    fireEvent.change(screen.getByLabelText('Lot #'), { target: { value: '123' } });
    fireEvent.click(searchButton());
    expect(await screen.findByText(/Errors must be fixed/)).toBeInTheDocument();
    expect(search).not.toHaveBeenCalled();
  });

  it('fills the screen from saved criteria and flags a half-entered date pair on search', async () => {
    savedCriteria = { germinatorTrayIds: [7], germinatorEntryFrom: '2026-01-05' };
    renderPage();
    await waitFor(() => expect(screen.getByLabelText('Germinator tray ID 1')).toHaveValue('7'));
    fireEvent.click(searchButton());
    expect(await screen.findByText(/Germinator entry: enter both/)).toBeInTheDocument();
    expect(search).not.toHaveBeenCalled();
  });

  it('clears saved criteria by saving an empty screen', async () => {
    renderPage();
    fireEvent.click(screen.getByRole('button', { name: /More filters/ }));
    fireEvent.click(await screen.findByRole('button', { name: 'Save criteria and search' }));
    await waitFor(() => expect(putCriteria).toHaveBeenCalledWith('CONSEP_GERM_TRAY_SEARCH', {}));
    expect(await screen.findByText('Saved search criteria cleared.')).toBeInTheDocument();
    expect(search).not.toHaveBeenCalled();
  });

  it('saves criteria then searches', async () => {
    renderPage();
    fireEvent.change(screen.getByLabelText('Germinator tray ID 2'), { target: { value: '55' } });
    fireEvent.click(screen.getByRole('button', { name: /More filters/ }));
    fireEvent.click(await screen.findByRole('button', { name: 'Save criteria and search' }));
    await waitFor(() => expect(putCriteria).toHaveBeenCalledWith(
      'CONSEP_GERM_TRAY_SEARCH',
      { germinatorTrayIds: [55] }
    ));
    await waitFor(() => expect(search).toHaveBeenCalledWith({ germinatorTrayIds: [55] }));
  });

  it('saves the column choice on the server', async () => {
    renderPage();
    fireEvent.change(screen.getByLabelText('Germinator tray ID 1'), { target: { value: '1311' } });
    fireEvent.click(searchButton());
    fireEvent.click(await screen.findByText('hide soak end'));
    await waitFor(() => expect(putCriteria).toHaveBeenCalledWith('CONSEP_GERM_TRAY_SEARCH_COLUMNS', { soakEndDate: false }));
  });
});

describe('germ tray search helpers', () => {
  it('requires both dates of a pair, in order', () => {
    expect(dateRangeErrors({})).toEqual({});
    expect(dateRangeErrors({ drybackFrom: '2026-01-01', drybackTo: '2026-01-01' })).toEqual({});
    expect(dateRangeErrors({ drybackTo: '2026-01-01' }).dryback).toMatch(/both/);
    expect(dateRangeErrors({ stratStartFrom: '2026-02-01', stratStartTo: '2026-01-01' }).stratStart)
      .toMatch(/must not be after/);
  });

  it('exports visible columns only, with screen headers and dates', () => {
    const row = {
      germinatorTrayId: 1311,
      activityTypeCd: 'G10',
      soakStartDate: '2026-03-12T00:00:00',
      soakEndDate: null,
      germinatorId: 'A'
    } as never;
    const [out] = toExportRows([row], { soakEndDate: false, germinatorId: false });
    expect(out['Germ Tray #']).toBe(1311);
    expect(out['Soak start']).toBe('2026-03-12');
    expect(out).not.toHaveProperty('Soak end');
    expect(out).not.toHaveProperty('Germ ID');
  });
});
