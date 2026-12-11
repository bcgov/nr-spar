import React from 'react';
import '@testing-library/jest-dom/vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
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
  it('sends each selected activity version, including a legacy null', async () => {
    const client = new QueryClient();
    render(
      <MemoryRouter>
        <QueryClientProvider client={client}>
          <CreateGermTray
            selectedRows={[row, { ...row, riaSkey: 13, activityUpdateTimestamp: null }]}
            onClose={vi.fn()}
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
});
