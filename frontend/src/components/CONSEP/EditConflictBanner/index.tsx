import React from 'react';
import { ActionableNotification } from '@carbon/react';
import './styles.scss';

type EditConflictBannerProps = {
  onReload: () => void;
};

// Mount only during a conflict so a later conflict displays a fresh notification.
const EditConflictBanner = ({ onReload }: EditConflictBannerProps) => (
  <ActionableNotification
    className="edit-conflict-banner"
    inline
    lowContrast
    kind="error"
    role="alert"
    aria-label="Close conflict message"
    title="Conflict detected"
    subtitle="Another user has updated this form. Please reload the page to view the latest information"
    actionButtonLabel="Reload form"
    onActionButtonClick={onReload}
  >
    <ul className="edit-conflict-banner__details">
      <li>Saving and submitting are temporarily disabled to prevent overwriting</li>
      <li>Reload the page to continue editing without losing further data</li>
      <li>Any unsaved changes will be lost</li>
    </ul>
  </ActionableNotification>
);

export default EditConflictBanner;
