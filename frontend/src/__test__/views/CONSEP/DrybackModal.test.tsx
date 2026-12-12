import React from 'react';
import {
  cleanup, render, screen, fireEvent, waitFor
} from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import DrybackModal from '../../../views/CONSEP/TestingActivities/GerminationContent/DrybackModal';

const getMock = vi.fn();
const putMock = vi.fn();
vi.mock('../../../api-service/consep/drybackAPI', () => ({
  getDryback: (...args: unknown[]) => getMock(...args),
  putDryback: (...args: unknown[]) => putMock(...args)
}));

const record = {
  riaSkey: 7,
  requestId: 'TST20170140',
  itemId: 'A',
  actualBeginDateTime: '2025-05-10T08:30:00',
  actualEndDateTime: null,
  dryWeight: 17.812,
  imbibedWeight: 26.438,
  drybackWeight: 25.08,
  drybackMoist: null,
  storageMc: 7.6,
  updateTimestamp: '2025-05-12T16:00:00'
};

const renderModal = (onClose = vi.fn()) => {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <DrybackModal
        riaKey="7"
        summary={{ activity: 'G64', lot: '07080U', species: 'SX' }}
        stratStartDt="2025-04-01"
        onClose={onClose}
      />
    </QueryClientProvider>
  );
  return onClose;
};

const valueOf = (id: string) => (document.getElementById(id) as HTMLInputElement).value;

describe('DrybackModal', () => {
  beforeEach(() => {
    getMock.mockReset().mockResolvedValue({ ...record });
    putMock.mockReset().mockImplementation((_key, body) => Promise.resolve({
      ...record, ...body, updateTimestamp: '2025-05-12T17:00:00'
    }));
  });

  it('shows the record with live calculations and saves nothing on open', async () => {
    renderModal();
    await waitFor(() => expect(valueOf('dryback-odwt')).toBe('16.458'));
    expect(screen.getByText('Request ID: TST20170140')).toBeInTheDocument();
    expect(valueOf('dryback-imbibedMoist')).toBe('37.7');
    expect(valueOf('dryback-targetThirtyMoist')).toBe('23.512');
    expect(valueOf('dryback-targetThirtyFiveMoist')).toBe('25.320');
    // Dryback M.C. only fills on Calculate.
    expect(valueOf('dryback-drybackMoist')).toBe('');

    fireEvent.click(screen.getByText('Close', { selector: 'button' }));
    await waitFor(() => expect(putMock).not.toHaveBeenCalled());
  });

  it('fills Dryback M.C. on Calculate and saves it with the read timestamp before closing', async () => {
    const onClose = renderModal();
    await waitFor(() => expect(valueOf('dryback-odwt')).toBe('16.458'));

    fireEvent.click(screen.getByRole('button', { name: 'Calculate' }));
    expect(valueOf('dryback-drybackMoist')).toBe('34.4');
    fireEvent.click(screen.getByText('Close', { selector: 'button' }));

    await waitFor(() => expect(onClose).toHaveBeenCalled());
    expect(putMock).toHaveBeenCalledTimes(1);
    expect(putMock).toHaveBeenCalledWith('7', expect.objectContaining({
      drybackMoist: 34.4,
      // Dates are defaulted only on a record with none yet.
      actualBeginDateTime: '2025-05-10T08:30:00',
      actualEndDateTime: null,
      updateTimestamp: '2025-05-12T16:00:00'
    }));
  });

  it('does not save an invalid value, and stays open until it is discarded', async () => {
    const onClose = renderModal();
    await waitFor(() => expect(valueOf('dryback-odwt')).toBe('16.458'));

    fireEvent.change(document.getElementById('dryback-drybackTime')!, { target: { value: '1000' } });
    expect(screen.getByText('Enter a whole number from 0 to 999')).toBeInTheDocument();
    fireEvent.click(screen.getByText('Close', { selector: 'button' }));

    const discard = await screen.findByRole('button', { name: 'Discard changes and close' });
    expect(onClose).not.toHaveBeenCalled();
    fireEvent.click(discard);
    expect(onClose).toHaveBeenCalled();
    expect(putMock).not.toHaveBeenCalled();
  });

  it('does not resend the edit when a failed save is discarded', async () => {
    putMock.mockRejectedValue(Object.assign(new Error('Server error'), { response: { status: 500 } }));
    // Unmount like the parent does, so the editor's unmount flush runs.
    const onClose = renderModal(vi.fn(() => { setTimeout(cleanup); }));
    await waitFor(() => expect(valueOf('dryback-odwt')).toBe('16.458'));

    fireEvent.change(document.getElementById('dryback-drybackTime')!, { target: { value: '5' } });
    fireEvent.click(screen.getByText('Close', { selector: 'button' }));
    const discard = await screen.findByRole('button', { name: 'Discard changes and close' });
    expect(putMock).toHaveBeenCalledTimes(1);

    fireEvent.click(discard);
    expect(onClose).toHaveBeenCalled();
    // The editor's unmount flush is gated off, so the discarded edit is not sent again.
    await new Promise((resolve) => { setTimeout(resolve, 50); });
    expect(putMock).toHaveBeenCalledTimes(1);
  });

  it('locks the fields while closing', async () => {
    putMock.mockReturnValue(new Promise(() => {}));
    renderModal();
    await waitFor(() => expect(valueOf('dryback-odwt')).toBe('16.458'));

    fireEvent.change(document.getElementById('dryback-drybackTime')!, { target: { value: '5' } });
    fireEvent.click(screen.getByText('Close', { selector: 'button' }));
    await waitFor(() => expect(document.getElementById('dryback-drybackTime')).toHaveAttribute('readonly'));
    expect(document.getElementById('dryback-beginDate')).toBeDisabled();
  });

  it('shows a conflict banner, locks edits, and reloads the latest dryback', async () => {
    putMock.mockRejectedValue(Object.assign(new Error('Conflict'), { response: { status: 409 } }));
    renderModal();
    await waitFor(() => expect(valueOf('dryback-odwt')).toBe('16.458'));

    fireEvent.change(document.getElementById('dryback-drybackTime')!, { target: { value: '5' } });
    await screen.findByText('Conflict detected');
    await waitFor(() => expect(document.getElementById('dryback-drybackTime')).toHaveAttribute('readonly'));
    expect(screen.getByRole('button', { name: 'Calculate' })).toBeDisabled();

    fireEvent.click(screen.getByRole('button', { name: 'Close conflict message' }));
    expect(screen.getByRole('button', { name: 'Reload form' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Reload form' }));
    await waitFor(() => expect(getMock).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(document.getElementById('dryback-drybackTime')).not.toHaveAttribute('readonly'));
    expect(screen.queryByRole('button', { name: 'Reload form' })).not.toBeInTheDocument();
  });

  it('validates against the last save, so a start date saved here cannot be cleared', async () => {
    getMock.mockResolvedValue({ ...record, actualBeginDateTime: null });
    renderModal();
    await waitFor(() => expect(valueOf('dryback-odwt')).toBe('16.458'));
    // The defaulted start date (strat start + 27) is saved by the first edit's autosave.
    fireEvent.change(document.getElementById('dryback-drybackTime')!, { target: { value: '5' } });
    await waitFor(() => expect(putMock).toHaveBeenCalledTimes(1), { timeout: 2000 });
    expect(putMock.mock.calls[0][1].actualBeginDateTime).toBe('2025-04-28T00:00:00');

    fireEvent.change(document.getElementById('dryback-beginDate')!, { target: { value: '' } });
    expect(await screen.findByText('A saved start date cannot be cleared')).toBeInTheDocument();
  });
});
