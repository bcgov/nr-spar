import React, { useRef } from 'react';
import { render, fireEvent } from '@testing-library/react';
import usePopupDismiss from '../../hooks/usePopupDismiss';

const Harness = ({ onClose }: { onClose: () => void }) => {
  const popupRef = useRef<HTMLDivElement>(null);
  const anchorRef = useRef<HTMLButtonElement>(null);
  usePopupDismiss(popupRef, anchorRef, onClose);
  return (
    <>
      <button type="button" ref={anchorRef}>More filters</button>
      <div ref={popupRef}>
        <span>inside</span>
      </div>
      <div role="dialog">
        <input aria-label="modal search" />
      </div>
      <span>outside</span>
    </>
  );
};

describe('usePopupDismiss', () => {
  it('closes on a click outside the popup', () => {
    const onClose = vi.fn();
    const { getByText } = render(<Harness onClose={onClose} />);
    fireEvent.click(getByText('inside'));
    fireEvent.click(getByText('More filters'));
    expect(onClose).not.toHaveBeenCalled();
    fireEvent.click(getByText('outside'));
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('stays open while the user works in a modal opened from the popup', () => {
    const onClose = vi.fn();
    const { getByLabelText } = render(<Harness onClose={onClose} />);
    const modalInput = getByLabelText('modal search');
    fireEvent.click(modalInput);
    fireEvent.keyDown(modalInput, { key: 'Escape' });
    expect(onClose).not.toHaveBeenCalled();
    fireEvent.keyDown(document.body, { key: 'Escape' });
    expect(onClose).toHaveBeenCalledTimes(1);
  });
});
