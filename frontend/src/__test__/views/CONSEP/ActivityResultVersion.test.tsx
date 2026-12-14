import React, { useEffect, useRef } from 'react';
import '@testing-library/jest-dom/vitest';
import { act, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import {
  afterEach, beforeEach, describe, expect, it, vi
} from 'vitest';
import ActivityResult from '../../../views/CONSEP/TestingActivities/ActivityResult';
import useTestAutosave from '../../../views/CONSEP/TestingActivities/hooks/useTestAutosave';
import { TestingTypes } from '../../../types/consep/TestingActivityType';

let removeReplicate: (replicateNumber: number) => void = () => {};
vi.mock('../../../views/CONSEP/TestingActivities/ActivityResult/constants', () => ({
  TABLE_TITLE: 'Replicates',
  getMccColumns: (_disabled: boolean, onDelete: typeof removeReplicate) => {
    removeReplicate = onDelete;
    return [];
  },
  getPurityColumns: (_disabled: boolean, _hideActions: boolean, onDelete: typeof removeReplicate) => {
    removeReplicate = onDelete;
    return [];
  }
}));
vi.mock('../../../components/GenericTable', () => ({ default: () => null }));

const calls = vi.fn();
const setAlert = vi.fn();
vi.mock('../../../api-service/consep/testingActivitiesAPI', () => ({
  default: (type: string, operation: string, params: unknown) => calls(type, operation, params)
}));

const Harness = ({ type = 'moistureTest' }: { type?: TestingTypes }) => {
  const autosave = useTestAutosave(type, '12', true);
  const tableBodyRef = useRef<HTMLTableSectionElement>(null);
  useEffect(() => {
    autosave.hydrate({ updateTimestamp: '2025-01-01T10:00:00.123456' }, [
      { riaKey: 12, replicateNumber: 1, replicateAccInd: 1 },
      { riaKey: 12, replicateNumber: 2, replicateAccInd: 1 }
    ]);
  }, []);
  return (
    <>
      <ActivityResult
        replicatesData={autosave.replicates}
        replicateType={type}
        riaKey={12}
        isEditable={!autosave.isConflict}
        initValidationErrors={{}}
        setAlert={setAlert}
        updateReplicates={autosave.setReplicates}
        onSaveBlockedChange={autosave.setReplicatesBlocked}
        runActivityMutation={autosave.runActivityMutation}
        requireReload={autosave.requireReload}
        tableBodyRef={tableBodyRef}
      />
      <div data-testid="replicates">{autosave.replicates.map((item) => item.replicateNumber).join(',')}</div>
      <div data-testid="conflict">{String(autosave.isConflict)}</div>
      <button type="button" onClick={() => autosave.updateActivityRecord({ riaComment: 'changed' })}>
        Edit comment
      </button>
      <button type="button" onClick={() => autosave.saveNow()}>Save now</button>
    </>
  );
};

describe('ActivityResult mutation versions', () => {
  beforeEach(() => {
    calls.mockReset();
    setAlert.mockReset();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it.each([
    { type: 'moistureTest' as const, bulk: false },
    { type: 'purityTest' as const, bulk: false },
    { type: 'moistureTest' as const, bulk: true }
  ])('reconciles $type bulk=$bulk before a comment autosave waiting on DELETE', async ({ type, bulk }) => {
    let finishDelete: (value: unknown) => void = () => {};
    const remaining = bulk ? [] : [{
      riaKey: 12,
      replicateNumber: type === 'moistureTest' ? 1 : 2,
      replicateAccInd: 1
    }];
    calls.mockImplementation((_type, operation) => {
      if (operation === (bulk ? 'deleteMultipleReplicates' : 'deleteSingleReplicate')) {
        return new Promise((resolve) => { finishDelete = resolve; });
      }
      if (operation === 'autosave') {
        return Promise.resolve({ data: { updateTimestamp: '2025-01-01T10:02:00.222222' } });
      }
      throw new Error(`Unexpected operation: ${operation}`);
    });
    const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
    const { unmount } = render(
      <QueryClientProvider client={client}><Harness type={type} /></QueryClientProvider>
    );
    await waitFor(() => expect(screen.getByTestId('replicates')).toHaveTextContent('1,2'));
    vi.useFakeTimers();
    if (bulk) {
      act(() => screen.getByRole('button', { name: 'Clear data' }).click());
      act(() => screen.getByRole('button', { name: 'Clear', exact: true }).click());
    } else {
      act(() => removeReplicate(1));
    }
    await act(async () => { await vi.advanceTimersByTimeAsync(0); });
    expect(calls).toHaveBeenCalledTimes(1);

    act(() => screen.getByRole('button', { name: 'Edit comment' }).click());
    await act(async () => { await vi.advanceTimersByTimeAsync(800); });
    expect(calls).toHaveBeenCalledTimes(1);

    await act(async () => {
      finishDelete({
        data: bulk ? [1, 2] : type === 'moistureTest' ? { replicatesList: remaining } : 1,
        headers: { 'x-activity-update-timestamp': '2025-01-01T10:01:00.111111' }
      });
      await vi.advanceTimersByTimeAsync(0);
    });
    expect(calls).toHaveBeenCalledTimes(2);
    expect(calls).toHaveBeenLastCalledWith(type, 'autosave', {
      riaKey: '12',
      payload: {
        activity: { riaComment: 'changed', updateTimestamp: '2025-01-01T10:01:00.111111' },
        replicates: remaining
      }
    });
    expect(screen.getByTestId('conflict')).toHaveTextContent('false');
    await act(async () => { await vi.advanceTimersByTimeAsync(1000); });
    expect(calls).toHaveBeenCalledTimes(2);
    unmount();
  });

  it('uses the returned version after a replicate deletion without recreating the row', async () => {
    calls.mockImplementation((_type, operation) => {
      if (operation === 'deleteSingleReplicate') {
        return Promise.resolve({
          data: { replicatesList: [{ riaKey: 12, replicateNumber: 1, replicateAccInd: 1 }] },
          headers: { 'x-activity-update-timestamp': '2025-01-01T10:01:00.111111' }
        });
      }
      if (operation === 'autosave') {
        return Promise.resolve({ data: { updateTimestamp: '2025-01-01T10:02:00.222222' } });
      }
      throw new Error(`Unexpected operation: ${operation}`);
    });
    const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
    render(<QueryClientProvider client={client}><Harness /></QueryClientProvider>);

    await waitFor(() => expect(screen.getByTestId('replicates')).toHaveTextContent('1,2'));
    act(() => removeReplicate(1));
    await waitFor(() => expect(screen.getByTestId('replicates')).toHaveTextContent(/^1$/));
    expect(calls).toHaveBeenCalledWith('moistureTest', 'deleteSingleReplicate', {
      riaKey: 12, replicateNumber: 1, version: '2025-01-01T10:00:00.123456'
    });

    act(() => screen.getByRole('button', { name: 'Edit comment' }).click());
    act(() => screen.getByRole('button', { name: 'Save now' }).click());
    await waitFor(() => expect(calls).toHaveBeenCalledWith(
      'moistureTest',
      'autosave',
      expect.objectContaining({
        payload: expect.objectContaining({
          activity: expect.objectContaining({ updateTimestamp: '2025-01-01T10:01:00.111111' }),
          replicates: [expect.objectContaining({ replicateNumber: 1 })]
        })
      })
    ));
  });

  it('requires a reload when a successful moisture delete omits the renumbered rows', async () => {
    calls.mockResolvedValue({
      data: null, headers: { 'x-activity-update-timestamp': '2025-01-01T10:01:00.111111' }
    });
    const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
    render(<QueryClientProvider client={client}><Harness /></QueryClientProvider>);

    await waitFor(() => expect(screen.getByTestId('replicates')).toHaveTextContent('1,2'));
    act(() => removeReplicate(1));
    await waitFor(() => expect(screen.getByTestId('conflict')).toHaveTextContent('true'));
    expect(setAlert).toHaveBeenCalledWith(
      false, 'Failed to delete replicate: The updated replicates were not returned. Reload before editing again.'
    );
    expect(screen.getByTestId('replicates')).toHaveTextContent('1,2');
  });

  it('removes the selected purity replicate when the response is its number', async () => {
    calls.mockResolvedValue({
      data: 1, headers: { 'x-activity-update-timestamp': '2025-01-01T10:01:00.111111' }
    });
    const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
    render(<QueryClientProvider client={client}><Harness type="purityTest" /></QueryClientProvider>);

    await waitFor(() => expect(screen.getByTestId('replicates')).toHaveTextContent('1,2'));
    act(() => removeReplicate(1));
    await waitFor(() => expect(screen.getByTestId('replicates')).toHaveTextContent(/^2$/));
    expect(screen.getByTestId('conflict')).toHaveTextContent('false');
  });
});
