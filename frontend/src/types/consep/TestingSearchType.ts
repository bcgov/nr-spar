export type TestingSearchResponseType = {
  seedlotDisplay: string;
  requestItem: string;
  species: string;
  activityId: string;
  testRank: string | null;
  currentTestInd: number;
  testCategoryCd: string;
  germinationPct: number | null;
  pv: string;
  moisturePct: number | null;
  purityPct: number | null;
  seedsPerGram: number | null;
  otherTestResult: number | null;
  testCompleteInd: 0 | -1 | null;
  acceptResultInd: 0 | -1 | null;
  significntStsInd: 0 | -1 | null;
  seedWithdrawalDate: string | null;
  revisedEndDt: string | null;
  actualBeginDtTm: string | null;
  actualEndDtTm: string | null;
  riaComment: string | null;
  requestSkey: number;
  reqId: string;
  itemId: string;
  seedlotSample: string;
  riaSkey: number;
  activityUpdateTimestamp: string | null;
  activityTypeCd: string;
  germTestInd: 0 | -1 | null;
  assignedTrayInd: 0 | -1 | null;
};

// Type for pagination details
export type PaginationInfoType = {
  totalElements: number;
  totalPages: number;
  pageNumber: number;
  pageSize: number;
};

export type PaginatedTestingSearchResponseType = {
  content: TestingSearchResponseType[];
  missingLotNumbers?: string[];
} & PaginationInfoType;

export type TestCodeType = {
  code: string;
  description: string;
};

export type ActivityIdType = {
  standardActivityId: string;
  activityDescription: string | null;
  activityTypeCd: string;
  testCategoryCd: string | null;
  significantStatusIndicator: 0 | -1;
  activityDuration: number | null;
  activityTimeUnit: string | null;
};

export type AddGermTestValidationResponseType = {
  germTest: boolean;
  matchesCurrentTypeCode: boolean;
  currentTypeCode: string | null;
};
