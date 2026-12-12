import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AxiosHeaders, AxiosResponse } from 'axios';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import useTestAutosave from '../../../views/CONSEP/TestingActivities/hooks/useTestAutosave';

const autosave = vi.fn();
vi.mock('../../../api-service/consep/testingActivitiesAPI', () => ({
  default: (_type: string, operation: string, params: unknown) => {
    if (operation === 'autosave') return autosave(params);
    throw new Error(`Unexpected operation: ${operation}`);
  }
}));

const response = <T,>(data: T, version?: string): AxiosResponse<T> => ({
  data,
  status: 200,
  statusText: 'OK',
  headers: version ? { 'x-activity-update-timestamp': version } : {},
  config: { headers: new AxiosHeaders() }
});

const renderAutosave = (version: string | null = '2025-01-01T10:00:00.123456') => {
  const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
  const hook = renderHook(() => useTestAutosave('purityTest', '12', true), {
    wrapper: ({ children }: { children: React.ReactNode }) => (
      <QueryClientProvider client={client}>{children}</QueryClientProvider>
    )
  });
  act(() => hook.result.current.hydrate({ riaComment: '', updateTimestamp: version }, []));
  return hook;
};

describe('useTestAutosave activity versions', () => {
  beforeEach(() => {
    autosave.mockReset();
  });

  it('waits for autosave before a mutation and uses its returned version on the next save', async () => {
    let finishSave: (value: AxiosResponse) => void = () => {};
    autosave
      .mockImplementationOnce(() => new Promise((resolve) => { finishSave = resolve; }))
      .mockResolvedValue(response({ updateTimestamp: '2025-01-01T10:03:00.333333' }));
    const { result } = renderAutosave();
    const mutation = vi.fn().mockResolvedValue(response([], '2025-01-01T10:02:00.222222'));

    act(() => result.current.updateActivityRecord({ riaComment: 'first edit' }));
    let save: Promise<boolean>;
    act(() => { save = result.current.saveNow(); });
    await waitFor(() => expect(autosave).toHaveBeenCalledTimes(1));

    let edit: Promise<unknown>;
    act(() => { edit = result.current.runActivityMutation(mutation); });
    expect(mutation).not.toHaveBeenCalled();
    await act(async () => {
      finishSave(response({ updateTimestamp: '2025-01-01T10:01:00.111111' }));
      await save;
      await edit;
    });
    expect(mutation).toHaveBeenCalledWith('2025-01-01T10:01:00.111111');

    act(() => result.current.updateActivityRecord({ riaComment: 'second edit' }));
    await act(async () => { await result.current.saveNow(); });
    expect(autosave.mock.calls[1][0].payload.activity.updateTimestamp)
      .toBe('2025-01-01T10:02:00.222222');
  });

  it('passes legacy null and blocks further writes when a version header is missing', async () => {
    const { result } = renderAutosave(null);
    const mutation = vi.fn().mockResolvedValue(response([]));
    await act(async () => {
      await expect(result.current.runActivityMutation(mutation)).rejects.toThrow(/Reload/);
    });
    expect(mutation).toHaveBeenCalledWith(null);
    expect(result.current.isConflict).toBe(true);
    await act(async () => { expect(await result.current.saveNow()).toBe(false); });

    await act(async () => {
      await expect(result.current.runActivityMutation(mutation)).rejects.toThrow(/reloaded/);
    });
    expect(mutation).toHaveBeenCalledTimes(1);
  });

  it('sends an explicit null version when autosaving a legacy activity', async () => {
    autosave.mockResolvedValue(response({ updateTimestamp: '2025-01-01T10:01:00.111111' }));
    const { result } = renderAutosave(null);
    act(() => result.current.updateActivityRecord({ riaComment: 'legacy edit' }));
    await act(async () => { await result.current.saveNow(); });
    expect(autosave.mock.calls[0][0].payload.activity).toMatchObject({ updateTimestamp: null });
  });

  it('holds a new autosave until a child mutation returns its version', async () => {
    let finishMutation: (value: AxiosResponse) => void = () => {};
    const mutation = vi.fn(() => new Promise<AxiosResponse>((resolve) => {
      finishMutation = resolve;
    }));
    autosave.mockResolvedValue(response({ updateTimestamp: '2025-01-01T10:03:00.333333' }));
    const { result } = renderAutosave();

    let edit: Promise<unknown>;
    act(() => { edit = result.current.runActivityMutation(mutation); });
    await waitFor(() => expect(mutation).toHaveBeenCalledTimes(1));
    expect(result.current.isActivityMutationRunning).toBe(true);
    await act(async () => { expect(await result.current.saveNow()).toBe(false); });
    act(() => result.current.updateActivityRecord({ riaComment: 'changed during delete' }));
    await act(async () => { expect(await result.current.saveNow()).toBe(false); });
    expect(autosave).not.toHaveBeenCalled();

    await act(async () => {
      finishMutation(response([], '2025-01-01T10:02:00.222222'));
      await edit;
    });
    expect(result.current.isActivityMutationRunning).toBe(false);
    await act(async () => { await result.current.saveNow(); });
    expect(autosave.mock.calls[0][0].payload.activity).toMatchObject({
      riaComment: 'changed during delete',
      updateTimestamp: '2025-01-01T10:02:00.222222'
    });
  });

  it('enters conflict when a child mutation returns 409', async () => {
    const { result } = renderAutosave();
    const mutation = vi.fn().mockRejectedValue({ response: { status: 409 } });
    await act(async () => {
      await expect(result.current.runActivityMutation(mutation)).rejects.toMatchObject({
        response: { status: 409 }
      });
    });
    expect(result.current.isConflict).toBe(true);
  });

  it('does not run a child mutation if an in-flight autosave conflicts after edits are reverted', async () => {
    let rejectSave: (error: unknown) => void = () => {};
    autosave.mockImplementationOnce(() => new Promise((_, reject) => {
      rejectSave = reject;
    }));
    const { result } = renderAutosave();
    const mutation = vi.fn().mockResolvedValue(response([], '2025-01-01T10:02:00.222222'));

    act(() => result.current.updateActivityRecord({ riaComment: 'unsaved edit' }));
    let save: Promise<boolean>;
    act(() => { save = result.current.saveNow(); });
    await waitFor(() => expect(autosave).toHaveBeenCalledTimes(1));

    let edit: Promise<unknown>;
    act(() => { edit = result.current.runActivityMutation(mutation); });
    act(() => result.current.updateActivityRecord({ riaComment: '' }));
    await act(async () => {
      rejectSave({ response: { status: 409, data: { code: 'EDIT_CONFLICT' } } });
      await expect(save).resolves.toBe(false);
      await expect(edit).rejects.toThrow(/conflict/i);
    });

    expect(result.current.isConflict).toBe(true);
    expect(mutation).not.toHaveBeenCalled();
  });
});
