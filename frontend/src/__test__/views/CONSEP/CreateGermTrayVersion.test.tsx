import React from 'react';
import '@testing-library/jest-dom/vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import CreateGermTray from '../../../views/CONSEP/TestingActivities/TestSearch/ToolbarControls/CreateGermTray';
import { TestingSearchResponseType } from '../../../types/consep/TestingSearchType';

const assign = vi.fn().mockResolvedValue([{ germinatorTrayId: 7 }]);
vi.mock('../../../api-service/consep/germinatorTrayAPI', () => ({
  assignGerminatorTrays: (...args: unknown[]) => assign(...args)
}));

const row: TestingSearchResponseType = {
  seedlotDisplay: '', requestItem: '', species: '', activityId: '', testRank: null,
  currentTestInd: 0, testCategoryCd: '', germinationPct: null, pv: '', moisturePct: null,
  purityPct: null, seedsPerGram: null, otherTestResult: null, testCompleteInd: null,
  acceptResultInd: null, significntStsInd: null, seedWithdrawalDate: null, revisedEndDt: null,
  actualBeginDtTm: null, actualEndDtTm: null, riaComment: null, requestSkey: 1, reqId: '',
  itemId: '', seedlotSample: '', riaSkey: 12, activityTypeCd: 'G10', germTestInd: null,
  assignedTrayInd: null, activityUpdateTimestamp: '2025-01-01T10:00:00.123456'
};

describe('Create Germ Tray activity versions', () => {
  beforeEach(() => {
    assign.mockReset().mockResolvedValue([{ germinatorTrayId: 7 }]);
  });

  it('sends each selected activity version, including a legacy null', async () => {
    const client = new QueryClient();
    render(
      <MemoryRouter>
        <QueryClientProvider client={client}>
          <CreateGermTray
            selectedRows={[row, { ...row, riaSkey: 13, activityUpdateTimestamp: null }]}
            onClose={vi.fn()}
            onConflictReload={vi.fn().mockResolvedValue(undefined)}
          />
        </QueryClientProvider>
      </MemoryRouter>
    );

    fireEvent.click(screen.getByRole('button', { name: 'Create germination tray' }));
    await waitFor(() => expect(assign).toHaveBeenCalledWith([
      expect.objectContaining({ riaSkey: 12, activityUpdateTimestamp: '2025-01-01T10:00:00.123456' }),
      expect.objectContaining({ riaSkey: 13, activityUpdateTimestamp: null })
    ]));
  });

  it('shows a locked conflict state and reloads search results on request', async () => {
    assign.mockRejectedValueOnce(Object.assign(
      new Error('Conflict'),
      { response: { status: 409, data: { code: 'EDIT_CONFLICT' } } }
    ));
    const onClose = vi.fn();
    const onConflictReload = vi.fn().mockResolvedValue(undefined);
    render(
      <MemoryRouter>
        <QueryClientProvider client={new QueryClient()}>
          <CreateGermTray
            selectedRows={[row]}
            onClose={onClose}
            onConflictReload={onConflictReload}
          />
        </QueryClientProvider>
      </MemoryRouter>
    );

    fireEvent.click(screen.getByRole('button', { name: 'Create germination tray' }));
    expect(await screen.findByText('Conflict detected')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Create germination tray' })).toBeDisabled();
    expect(screen.queryByText('Assign germinator trays API request failed')).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Reload form' }));
    await waitFor(() => expect(onConflictReload).toHaveBeenCalledTimes(1));
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('keeps the conflict state visible if reloading search results fails', async () => {
    assign.mockRejectedValueOnce(Object.assign(
      new Error('Conflict'),
      { response: { status: 409, data: { code: 'EDIT_CONFLICT' } } }
    ));
    const onConflictReload = vi.fn().mockRejectedValue(new Error('Search failed'));
    render(
      <MemoryRouter>
        <QueryClientProvider client={new QueryClient()}>
          <CreateGermTray
            selectedRows={[row]}
            onClose={vi.fn()}
            onConflictReload={onConflictReload}
          />
        </QueryClientProvider>
      </MemoryRouter>
    );

    fireEvent.click(screen.getByRole('button', { name: 'Create germination tray' }));
    await screen.findByText('Conflict detected');
    fireEvent.click(screen.getByRole('button', { name: 'Reload form' }));

    expect(await screen.findByText('Failed to reload the latest search results. Please try again.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Create germination tray' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Reload form' })).toBeInTheDocument();
  });
});
