import type { ValidationErrorType } from '../../../../utils/ConsepSearchUtils';

export type CspRequestSearchRequest = {
  requestId?: string;
  seedlotNumber?: string;
  species?: string;
  requestYear?: number;
  requestTypes?: string[];
  requestStatuses?: string[];
  priority?: 'priority' | 'nonPriority';
  dates?: 'PLANNED' | 'ACTUAL';
  perOwner?: boolean;
  fundingSource?: string;
  extractoryClientNumber?: string;
  extractoryLocationCode?: string;
  requestAgencyClientNumber?: string;
  requestAgencyLocationCode?: string;
  coneSeedReceivedFrom?: string;
  coneSeedReceivedTo?: string;
  registeredFrom?: string;
  registeredTo?: string;
  extractionFrom?: string;
  extractionTo?: string;
  blendedFrom?: string;
  blendedTo?: string;
  testingFrom?: string;
  testingTo?: string;
  processingFrom?: string;
  processingTo?: string;
};

export type CspRequestDateRange = {
  label: string;
  from: keyof CspRequestSearchRequest;
  to: keyof CspRequestSearchRequest;
};

export type CspRequestSearchValidation = {
  seedlotNumber: ValidationErrorType;
  requestId: ValidationErrorType;
  requestYear: ValidationErrorType;
  requestTypes: ValidationErrorType;
  requestStatuses: ValidationErrorType;
  extractoryClient: ValidationErrorType;
  extractoryLocation: ValidationErrorType;
  requestAgencyClient: ValidationErrorType;
  requestAgencyLocation: ValidationErrorType;
};
