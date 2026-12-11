import React from 'react';
import { vi, describe, it, expect } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import '@testing-library/jest-dom/vitest';
import EditConflictBanner from '../../components/CONSEP/EditConflictBanner';

describe('EditConflictBanner', () => {
  it('shows the conflict explanation and reloads when requested', () => {
    const onReload = vi.fn();
    render(<EditConflictBanner onReload={onReload} />);

    expect(screen.getByRole('alert')).toBeInTheDocument();
    expect(screen.getByText('Conflict detected')).toBeInTheDocument();
    expect(screen.getByText(/Another user has updated this form/)).toBeInTheDocument();
    expect(screen.getByText(/Saving and submitting are temporarily disabled/)).toBeInTheDocument();
    expect(screen.getByText(/Reload the page to continue editing/)).toBeInTheDocument();
    expect(screen.getByText('Any unsaved changes will be lost')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Reload form' }));
    expect(onReload).toHaveBeenCalledTimes(1);
  });

  it('dismisses the message without reloading and appears for a new conflict', () => {
    const onReload = vi.fn();
    const { rerender } = render(<EditConflictBanner onReload={onReload} />);

    fireEvent.click(screen.getByRole('button', { name: 'Close conflict message' }));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(onReload).not.toHaveBeenCalled();
    expect(screen.getByRole('status')).toHaveTextContent(/Conflict detected/);
    fireEvent.click(screen.getByRole('button', { name: 'Reload form' }));
    expect(onReload).toHaveBeenCalledTimes(1);

    rerender(<></>);
    onReload.mockClear();
    rerender(<EditConflictBanner onReload={onReload} />);
    expect(screen.getByRole('alert')).toBeInTheDocument();
  });
});
