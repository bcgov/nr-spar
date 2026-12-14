import React, { useEffect } from 'react';

import prefix from '../styles/classPrefix';

/**
 * Closes a popup (e.g. a "More filters" panel) on Escape or a click outside it.
 * Clicks on the anchor button, and on date picker calendars, combo box menus and
 * modals opened from the popup (which render in portals outside it) are ignored. If focus was inside the
 * popup it moves back to the anchor.
 */
const usePopupDismiss = (
  popupRef: React.RefObject<HTMLElement | null>,
  anchorRef: React.RefObject<HTMLElement | null>,
  onClose: () => void
) => {
  useEffect(() => {
    const dismissPopup = () => {
      if (popupRef.current?.contains(document.activeElement)) {
        anchorRef.current?.focus();
      }
      onClose();
    };

    const isInModal = (target: HTMLElement) => !!target.closest(`[role="dialog"], .${prefix}--modal`);

    const handleClickOutside = (event: MouseEvent) => {
      const target = event.target as HTMLElement;
      if (popupRef.current?.contains(target) || anchorRef.current?.contains(target)) return;
      if (target.closest('.flatpickr-calendar, .cds--list-box__menu') || isInModal(target)) return;
      dismissPopup();
    };
    const handleEscape = (event: KeyboardEvent) => {
      // Escape in a modal closes the modal, not the popup behind it.
      if (event.key === 'Escape' && !isInModal(event.target as HTMLElement)) dismissPopup();
    };

    document.addEventListener('click', handleClickOutside);
    document.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('click', handleClickOutside);
      document.removeEventListener('keydown', handleEscape);
    };
  }, [onClose, popupRef, anchorRef]);
};

export default usePopupDismiss;
