import React, { useRef } from 'react';
import {
  Button, FlexGrid, InlineNotification, Row
} from '@carbon/react';

import usePopupDismiss from '../../../hooks/usePopupDismiss';
import './styles.scss';

type SearchFilterPopoverProps = {
  /** The "More filters" button; focus returns to it when the panel closes. */
  anchorRef: React.RefObject<HTMLElement | null>;
  onClose: () => void;
  onSaveCriteria: () => void;
  isSavingCriteria: boolean;
  hasValidationErrors: boolean;
  onClearFilters: () => void;
  /** Shown above the filters, e.g. when a drop-down list failed to load. */
  errorMessage?: string;
  children: React.ReactNode;
};

/**
 * The "More filters" panel of a CONSEP search screen: the screen's own filter rows,
 * then "Save search criteria" and "Clear filters". Closes on Escape or an outside click.
 */
const SearchFilterPopover = ({
  anchorRef,
  onClose,
  onSaveCriteria,
  isSavingCriteria,
  hasValidationErrors,
  onClearFilters,
  errorMessage,
  children
}: SearchFilterPopoverProps) => {
  const popupRef = useRef<HTMLDivElement>(null);

  usePopupDismiss(popupRef, anchorRef, onClose);

  return (
    <div ref={popupRef} className="consep-search-filter-popover">
      <FlexGrid>
        {errorMessage && (
          <InlineNotification
            lowContrast
            kind="error"
            subtitle={errorMessage}
          />
        )}
        {children}
        <Row className="button-row">
          <Button
            size="md"
            kind="tertiary"
            onClick={onSaveCriteria}
            disabled={isSavingCriteria || hasValidationErrors}
          >
            Save search criteria
          </Button>
          <Button
            size="md"
            kind="tertiary"
            onClick={onClearFilters}
          >
            Clear filters
          </Button>
        </Row>
      </FlexGrid>
    </div>
  );
};

export default SearchFilterPopover;
