/* eslint-disable camelcase */
import type { TestingSearchResponseType } from '../../../../../../types/consep/TestingSearchType';

export interface GermTrayOptions {
  printDishLabels: boolean;
  printGerminationTrayLabels: boolean;
  printGerminationCoverSheet: boolean;
  printGerminationTestRecord: boolean;
}

export interface CreateGermTrayProps {
  selectedRows: TestingSearchResponseType[];
  onClose: () => void;
  onConflictReload: () => Promise<void>;
}

export interface CreateGermTrayRequest {
  activityTypeCd: string;
  riaSkey: number;
  actualBeginDtTm: string | null;
  activityUpdateTimestamp: string | null;
}
