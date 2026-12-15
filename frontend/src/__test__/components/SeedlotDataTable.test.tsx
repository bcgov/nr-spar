import React from 'react';
import { fireEvent, render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { vi } from 'vitest';
import { SeedlotDisplayType } from '../../types/SeedlotType';
import SeedlotDataTable from '../../components/SeedlotTable/Table';
import { SeedlotDataTableProps } from '../../components/SeedlotTable/definitions';
import { TableText } from '../../components/SeedlotTable/constants';

const mockSeedlotData: SeedlotDisplayType[] = [
  {
    seedlotNumber: '12345',
    seedlotClass: 'A-class',
    seedlotSpecies: 'SX - Spruce Hybrid',
    seedlotStatus: 'Approved',
    entryUserId: 'user1',
    entryTimestamp: 'Jan 01, 2023',
    applicantAgency: '00012797',
    locationCode: '01',
    createdAt: 'Jan 01, 2023',
    lastUpdatedAt: 'Jun 15, 2023',
    approvedAt: 'Mar 01, 2023'
  },
  {
    seedlotNumber: '67890',
    seedlotClass: 'B-class',
    seedlotSpecies: 'PLI - Lodgepole Pine',
    seedlotStatus: 'Pending',
    entryUserId: '--',
    entryTimestamp: '--',
    applicantAgency: '00012797',
    locationCode: '02',
    createdAt: 'Feb 01, 2023',
    lastUpdatedAt: 'Jul 20, 2023',
    approvedAt: '--'
  }
];

const renderTable = (overrides: Partial<SeedlotDataTableProps> = {}) => {
  const props: SeedlotDataTableProps = {
    seedlotData: mockSeedlotData,
    navigate: () => {},
    isSortable: true,
    showSearch: true,
    showPagination: false,
    tablePagination: <div />,
    isTscAdmin: false,
    sortColumn: null,
    sortDirection: 'NONE',
    onSort: vi.fn(),
    searchValue: '',
    onSearchChange: vi.fn(),
    onSearchSubmit: vi.fn(),
    ...overrides
  };
  render(
    <QueryClientProvider client={new QueryClient()}>
      <SeedlotDataTable {...props} />
    </QueryClientProvider>
  );
  return props;
};

describe('SeedlotDataTable (server-side search and sort)', () => {
  it('renders the rows it is given, unfiltered', () => {
    renderTable();
    expect(screen.getByText('12345')).toBeInTheDocument();
    expect(screen.getByText('67890')).toBeInTheDocument();
  });

  it('reports typing instead of filtering rows itself', () => {
    const props = renderTable();
    fireEvent.change(screen.getByPlaceholderText(TableText.searchPlaceholder), { target: { value: 'pli' } });

    expect(props.onSearchChange).toHaveBeenCalledWith('pli');
    // Filtering is the server's job: both rows are still shown.
    expect(screen.getByText('12345')).toBeInTheDocument();
  });

  it('searches immediately on Enter', () => {
    const props = renderTable();
    const input = screen.getByPlaceholderText(TableText.searchPlaceholder);
    fireEvent.change(input, { target: { value: 'sx' } });
    fireEvent.keyDown(input, { key: 'Enter' });

    expect(props.onSearchSubmit).toHaveBeenCalledWith('sx');
  });

  it('reports header clicks for server-side sorting', () => {
    const props = renderTable();
    fireEvent.click(screen.getByText('Seedlot number'));

    expect(props.onSort).toHaveBeenCalledWith('seedlotNumber');
  });

  it('shows a no-match row and keeps the search box when nothing matches', () => {
    renderTable({ seedlotData: [], searchValue: 'zzz' });

    expect(screen.getByText(TableText.noSearchMatch)).toBeInTheDocument();
    expect(screen.getByPlaceholderText(TableText.searchPlaceholder)).toBeInTheDocument();
  });

  it('hides the search box when search is off', () => {
    renderTable({ showSearch: false });
    expect(screen.queryByPlaceholderText(TableText.searchPlaceholder)).toBeNull();
  });
});
