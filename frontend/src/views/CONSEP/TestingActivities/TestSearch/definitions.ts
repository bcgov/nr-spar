import type { ValidationErrorType } from '../../../../utils/ConsepSearchUtils';

export type ActivitySearchRequest = {
  lotNumbers?: string[];
  testTypes?: string[];
  activityIds?: string[];
  germinatorTrayId?: number;
  seedWithdrawalStartDate?: string;
  seedWithdrawalEndDate?: string;
  includeHistoricalTests?: boolean;
  germTestsOnly?: boolean;
  requestId?: string;
  requestType?: string;
  requestYear?: number;
  orchardId?: string;
  testCategoryCd?: string;
  testRank?: string;
  species?: string;
  actualBeginDateFrom?: string;
  actualBeginDateTo?: string;
  actualEndDateFrom?: string;
  actualEndDateTo?: string;
  revisedStartDateFrom?: string;
  revisedStartDateTo?: string;
  revisedEndDateFrom?: string;
  revisedEndDateTo?: string;
  germTrayAssignment?: number;
  completeStatus?: number;
  acceptanceStatus?: number;
  seedlotClass?: 'A' | 'B';
  familyLotsOnly?: boolean;
};

export type ActivitySearchValidation = {
  lotNumbers: ValidationErrorType[];
  germinatorTray: ValidationErrorType;
  requestId: ValidationErrorType;
  requestYear: ValidationErrorType;
  orchardId: ValidationErrorType;
};

export interface ExportMutationVariables {
  filter: ActivitySearchRequest;
  sortBy?: string;
  sortDirection?: 'asc' | 'desc';
}
