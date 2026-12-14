import { PaginationInfoType } from '../SearchTypes';

/** Search view: planned or actual dates per request, or one row per original owner. */
export type CspRequestView = 'PLANNED' | 'ACTUAL' | 'OWNERS';

export type CspRequestSearchResponseType = {
  requestSkey: number;
  reqId: string;
  requestItem: string;
  itemId: string;
  requestTypeSt: string;
  sprRqstStatusSt: string;
  sprRqstStsDsc: string;
  priorityDt: string | null;
  species: string;
  requestComment: string | null;
  seedlotSample: string;
  seedlotDisplay: string;
  seedlotClass: string | null;
  noOfContainers: number | null;
  clctnVolume: number | null;
  seedQuantity: number | null;
  originalSeedQty: number | null;
  originalPotentialTrees: number | null;
  extrctCliNumber: string | null;
  extrctCliLocnCd: string | null;
  extrctCliAcrnm: string | null;
  extrctCliName: string | null;
  extrctCliCity: string | null;
  rqstCliNumber: string | null;
  rqstCliLocnCd: string | null;
  rqstCliAcrnm: string | null;
  rqstCliName: string | null;
  rqstCliCity: string | null;
  sparFundSrceSt: string | null;
  sparFundSrceDsc: string | null;
  multipleOwner: 0 | -1 | null;
  requestYr: number;
  requestSequence: number;
  sampleId: string | null;
  lstTscCmntDt: string | null;
  coneSeedRcvdDt: string | null;
  prcndDt: string | null;
  registeredDt: string | null;
  extrctDt: string | null;
  blendedDt: string | null;
  testingCmpltDt: string | null;
  processDt: string | null;
  processngCmpltDt: string | null;
  lngtermStrgStDt: string | null;
};

export type PaginatedCspRequestSearchResponseType = {
  content: CspRequestSearchResponseType[];
} & PaginationInfoType;
