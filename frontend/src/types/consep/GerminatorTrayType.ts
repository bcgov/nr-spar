export type GermTrayCreateResponseType = {
  activityTypeCd: string;
  germinatorTrayId: number;
  actualStartDate: string;
};

/** A tray as stored, from `GET /api/germinator-trays?ids=` or the tray search. */
export type GermTrayType = {
  germinatorTrayId: number;
  activityTypeCd: string;
  actualStartDate: string | null;
  dateCreated: string | null;
  revisionCount: number;
  systemTrayNo: number | null;
  germinatorId: string | null;
};

export type GerminatorIdAssignResponseDto = {
  germinatorTrayId: number;
  germinatorId: string | null;
  /** The tray's revision after the update; send it with the next change. */
  revisionCount: number;
};

export type GermTrayTestType = {
  germinatorTrayId: number;
  requestId: string;
  seedlotNumber: string;
  soakEndDate: string | null;
  warmStratStartDate: string | null;
  drybackStartDate: string | null;
  germinatorEntry: string | null;
  stratStartDate: string | null;
  testCompleteInd: -1 | 0;
  acceptResultInd: -1 | 0;
  vegetationSt: string | null;
  germinatorId: string | null;
  riaSkey: number | null;
  updateTimestamp: string | null;
};

export type GermTrayDeleteContentType = {
  riaSkey: number;
  updateTimestamp: string | null;
};

/** Body of `POST /api/germinator-trays/search`; every field is optional, dates are yyyy-mm-dd. */
export type GermTraySearchRequest = {
  germinatorTrayIds?: number[];
  testTypes?: string[];
  activityIds?: string[];
  seedlotOrFamilyLot?: string;
  requestIdOrItem?: string;
  species?: string;
  requestType?: string;
  actualStartDateFrom?: string;
  actualStartDateTo?: string;
  germinatorEntryFrom?: string;
  germinatorEntryTo?: string;
  drybackFrom?: string;
  drybackTo?: string;
  stratStartFrom?: string;
  stratStartTo?: string;
};

/** A tray search row: the tray plus the earliest stage dates of its tests. */
export type GermTraySearchResultType = GermTrayType & {
  soakStartDate: string | null;
  soakEndDate: string | null;
  warmStratStartDate: string | null;
  drybackStartDate: string | null;
  stratStartDate: string | null;
  germinatorEntry: string | null;
  revisedEndDate: string | null;
};
