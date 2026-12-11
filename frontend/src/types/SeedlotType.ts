import { StatusColourMap } from '../components/StatusTag/definitions';
import { AllStepData, ProgressIndicatorConfig } from '../views/Seedlot/ContextContainerClassA/definitions';
import { CodeDescResType } from './CodeDescResType';
import { SingleParentTreeGeneticObj } from './ParentTreeGeneticQualityType';
import { GeneticTrait, MeanGeomDataType } from './PtCalcTypes';
import { SeedlotPatchPayloadType } from './SeedlotRegistrationTypes';
import { SpuDto } from './SpuDto';

type EffectiveDateRange = {
  effectiveDate: string,
  expiryDate: string
}

type GeneticClass = {
  description: string,
  effectiveDateRange: EffectiveDateRange,
  updateTimestamp: string,
  geneticClassCode: string
}

export type SeedlotStatusCode = 'APP' | 'CAN' | 'COM' | 'EXP' | 'INC' | 'PND' | 'SUB';

type SeedlotStatus = {
  description: keyof typeof StatusColourMap,
  effectiveDateRange: EffectiveDateRange,
  updateTimestamp: string,
  seedlotStatusCode: SeedlotStatusCode
}

/**
 * Used for seedlot table and detail page.
 */
export type SeedlotDisplayType = {
  seedlotNumber: string,
  seedlotClass: string,
  seedlotSpecies: string,
  seedlotStatus: keyof typeof StatusColourMap,
  entryUserId: string,
  entryTimestamp: string,
  applicantAgency: string,
  locationCode: string,
  createdAt: string,
  lastUpdatedAt: string,
  approvedAt: string
}

/**
 * Used for seedlot applicant information
 */
export type SeedlotApplicantType = {
  agency: string,
  locationCode: string,
  email: string,
  species: string,
  source: string,
  willRegister: boolean,
  isBcSource: boolean,
  superiorProvenance?: boolean
}

/**
 * Data def from backend
 */
export type SeedlotType = {
  id: string, // seedlot number
  seedlotStatus: SeedlotStatus,
  comment: string,
  applicantClientNumber: string,
  applicantLocationCode: string,
  applicantEmailAddress: string,
  vegetationCode: string,
  geneticClass: GeneticClass,
  seedlotSource: {
    seedlotSourceCode: string,
    description: string,
    isDefault: boolean
  } | null,
  intendedForCrownLand: boolean,
  sourceInBc: boolean,
  collectionClientNumber: string,
  collectionLocationCode: string,
  collectionStartDate: string,
  collectionEndDate: string,
  numberOfContainers: number,
  containerVolume: number,
  totalConeVolume: number,
  interimStorageClientNumber: string,
  interimStorageLocationCode: string,
  interimStorageStartDate: string,
  interimStorageEndDate: string,
  interimStorageFacilityCode: string,
  femaleGameticContributionMethod: string,
  maleGameticContributionMethod: string,
  producedThroughControlledCross: boolean,
  producedWithBiotechnologicalProcesses: boolean,
  pollenContaminationPresentInOrchard: boolean,
  pollenContaminationPercentage: number,
  pollenContaminantBreedingValue: number,
  pollenContaminationMethodCode: string,
  totalParentTrees: number,
  smpSuccessPercentage: number,
  effectivePopulationSize: number,
  testedParentTreeContributionPercentage: number,
  coancestry: number,
  parentsOutsideTheOrchardUsedInSmp: number,
  nonOrchardPollenContaminationPercentage: number,
  extractionClientNumber: string,
  extractionLocationCode: string,
  extractionStartDate: string,
  extractionEndDate: string,
  storageClientNumber: string,
  storageLocationCode: string,
  temporaryStorageStartDate: string,
  temporaryStorageEndDate: string,
  declarationOfTrueInformationUserId: string,
  declarationOfTrueInformationTimestamp: string,
  auditInformation: {
    entryUserId: string,
    entryTimestamp: string,
    updateUserId: string,
    updateTimestamp: string
  },
  revisionCount: number,
  seedPlanUnitId: number,
  bgcZoneCode: string | null,
  bgcZoneDescription: string | null,
  bgcSubzoneCode: string | null,
  variant: string | null,
  becVersionId: number | null,
  elevation: number | null,
  latitudeDegrees: number | null,
  latitudeMinutes: number | null,
  latitudeSeconds: number | null,
  longitudeDegrees: number | null,
  longitudeMinutes: number | null,
  longitudeSeconds: number | null,
  collectionElevation: number | null,
  collectionElevationMin: number | null,
  collectionElevationMax: number | null,
  collectionLatitudeDeg: number | null,
  collectionLatitudeMin: number | null,
  collectionLatitudeSec: number | null,
  collectionLatitudeCode: string | null,
  collectionLongitudeDeg: number | null,
  collectionLongitudeMin: number | null,
  collectionLongitudeSec: number | null,
  collectionLongitudeCode: string | null,
  elevationMin: number | null,
  elevationMax: number | null,
  latitudeDegMin: number | null,
  latitudeMinMin: number | null,
  latitudeSecMin: number | null,
  latitudeDegMax: number | null,
  latitudeMinMax: number | null,
  latitudeSecMax: number | null,
  longitudeDegMin: number | null,
  longitudeMinMin: number | null,
  longitudeSecMin: number | null,
  longitudeDegMax: number | null,
  longitudeMinMax: number | null,
  longitudeSecMax: number | null,
  smpMeanBvGrowth: number,
  areaOfUseComment: string | null,
  approvedUserId: string | null,
  approvedTimestamp: string | null,
  orgUnitNo: number | null,
  collectionLocationDesc: string | null,
  // Superior provenance (B+) id; only migrated legacy B+ seedlots have one.
  provenanceId: number | null,
  collectionAreaRadius: number | null,
  captureMethodCode: string | null,
  seedPlanZoneCode: string | null,
  seedCoastAreaCode: string | null,
  numberTreesFromCode: string | null,
}

export type SeedlotCollectionGeometryType = {
  seedlotNumber: string,
  featureArea: number | null,
  featurePerimeter: number | null
};

export type SeedlotBclassDetailType = {
  aouSpzList: SeedPlanZoneDto[],
  collectionGeometry: SeedlotCollectionGeometryType | null,
  provenanceId: number | null,
  // Null when there is no provenance or its oracle-api lookup failed.
  provenanceDescription: string | null
};

export type SeedPlanZoneDto = {
  isPrimary: boolean
} & CodeDescResType;

export type SeedPlanZoneOracleDto = {
  effectiveDate: string,
  expiryDate: string
} & CodeDescResType;

export type SeedlotCalculationsResultsType = {
  traitCode: string,
  traitValue: number,
  calculatedValue: number,
  testedParentTreePerc: number
}

/**
 * The seedlot data returned from backend that contains additional information
 * such as seed plan zone.
 */
export type RichSeedlotType = {
  seedlot: SeedlotType,
  primarySpu: SpuDto | null,
  primarySpz: SeedPlanZoneDto | null,
  additionalSpzList: SeedPlanZoneDto[],
  calculatedValues: SeedlotCalculationsResultsType[],
  bClassDetail?: SeedlotBclassDetailType | null
}

/**
 * One row from POST /api/seedlots/search (SeedlotSearchResultDto on the backend).
 * Timestamps are UTC local date-times without a zone, e.g. 2026-05-01T10:00:00.
 */
export type SeedlotSearchResultType = {
  seedlotNumber: string,
  statusCode: SeedlotStatusCode,
  statusDescription: keyof typeof StatusColourMap,
  geneticClassCode: string | null,
  species: string,
  applicantClientNumber: string,
  applicantLocationCode: string,
  intendedForCrownLand: boolean | null,
  collectionStartDate: string | null,
  declaredUserId: string | null,
  declaredAt: string | null,
  approvedAt: string | null,
  createdAt: string,
  updatedAt: string
}

export type SeedlotsReturnType = {
  seedlots: SeedlotType[],
  totalCount: number
}

export type SeedlotCreateResponseType = {
  seedlotNumber: string,
  seedlotStatusCode: SeedlotStatusCode
}

export type CollectionFormSubmitType = {
  collectionClientNumber: string,
  collectionLocnCode: string,
  collectionStartDate: string,
  collectionEndDate: string,
  noOfContainers: string,
  volPerContainer: string,
  clctnVolume: string,
  seedlotComment: string,
  coneCollectionMethodCodes: Array<number>
}

export type BClassCollectionFormSubmitType = {
  collectionClientNumber: string,
  collectionLocnCode: string,
  collectionStartDate: string,
  collectionEndDate: string,
  noOfContainers: number,
  volPerContainer: number,
  clctnVolume: number,
  seedlotComment: string,
  coneCollectionMethodCodes: Array<number>,
  collectionLocationDesc: string,
  orgUnitNo: number | null,
  collectionStandardMetInd: boolean,
  collectionAreaRadius: number | null,
  captureMethodCode: string,
  seedPlanZoneCode: string | null,
  collectionSeedPlanZoneInd: boolean,
  seedCoastAreaCode: string | null,
  collectionBgcValidatedInd: boolean,
  numberTreesFromCode: string,
  isLotSplitInd: boolean,
  // Read only: the backend keeps the stored value.
  provenanceId: number | null,
  collectionLatitudeDeg: number,
  collectionLatitudeMin: number,
  collectionLatitudeSec: number,
  collectionLongitudeDeg: number,
  collectionLongitudeMin: number,
  collectionLongitudeSec: number,
  collectionElevation: number | null,
  collectionElevationMin: number | null,
  collectionElevationMax: number | null,
  elevationMin: number | null,
  elevationMax: number | null,
  latitudeDegMin: number | null,
  latitudeMinMin: number | null,
  latitudeDegMax: number | null,
  latitudeMinMax: number | null,
  longitudeDegMin: number | null,
  longitudeMinMin: number | null,
  longitudeDegMax: number | null,
  longitudeMinMax: number | null,
  latitudeSecMin: number | null,
  latitudeSecMax: number | null,
  longitudeSecMin: number | null,
  longitudeSecMax: number | null,
  areaOfUseComment: string | null,
  collectionLatitudeCode: string,
  collectionLongitudeCode: string,
  bgcZoneCode: string,
  bgcZoneDescription: string,
  bgcSubzoneCode: string,
  variant: string | null,
  becVersionId: number | null,
  collectionGeometryGeoJson: string | null
}

export type SingleOwnerFormSubmitType = {
  ownerClientNumber: string,
  ownerLocnCode: string,
  originalPctOwned: number,
  originalPctRsrvd: number,
  originalPctSrpls: number,
  methodOfPaymentCode: string,
  sparFundSrceCode: string
}

export type InterimFormSubmitType = {
  intermStrgClientNumber: string,
  intermStrgLocnCode: string,
  intermStrgStDate: string,
  intermStrgEndDate: string,
  intermOtherFacilityDesc: string,
  intermFacilityCode: string
}

export type OrchardFormSubmitType = {
  primaryOrchardId: string | null,
  secondaryOrchardId: string | null,
  femaleGameticMthdCode: string,
  maleGameticMthdCode: string,
  controlledCrossInd: boolean,
  biotechProcessesInd: boolean,
  pollenContaminationInd: boolean,
  pollenContaminationPct: number,
  contaminantPollenBv: number,
  pollenContaminationMthdCode: string
}

export type ParentTreeFormSubmitType = {
  seedlotNumber: string,
  parentTreeId: number,
  parentTreeNumber: string,
  coneCount: number,
  pollenCount: number,
  smpSuccessPct: number,
  nonOrchardPollenContamPct: number,
  amountOfMaterial: number,
  proportion: number,
  parentTreeGeneticQualities: Array<SingleParentTreeGeneticObj>
}

export type SeedlotFormSmpParentOutsideType = {
  smpParentsOutside: number
}

export type ExtractionFormSubmitType = {
  extractoryClientNumber: string,
  extractoryLocnCode: string,
  extractionStDate: string | null,
  extractionEndDate: string | null,
  storageClientNumber: string,
  storageLocnCode: string,
  temporaryStrgStartDate: string | null
  temporaryStrgEndDate: string | null
}

export type SeedlotAClassSubmitType = {
  seedlotFormCollectionDto: CollectionFormSubmitType,
  seedlotFormOwnershipDtoList: Array<SingleOwnerFormSubmitType>,
  seedlotFormInterimDto: InterimFormSubmitType,
  seedlotFormOrchardDto: OrchardFormSubmitType,
  seedlotFormParentTreeDtoList: Array<ParentTreeFormSubmitType>,
  seedlotFormParentTreeSmpDtoList: Array<ParentTreeFormSubmitType>,
  seedlotFormSmpParentOutsideDto: SeedlotFormSmpParentOutsideType,
  seedlotFormExtractionDto: ExtractionFormSubmitType
}

export type SeedlotReviewElevationLatLongDto = {
  minElevation: number,
  maxElevation: number,
  minLatitudeDeg: number,
  minLatitudeMin: number,
  minLatitudeSec: number,
  maxLatitudeDeg: number,
  maxLatitudeMin: number,
  maxLatitudeSec: number,
  minLongitudeDeg: number,
  minLongitudeMin: number,
  minLongitudeSec: number,
  maxLongitudeDeg: number,
  maxLongitudeMin: number,
  maxLongitudeSec: number,
  areaOfUseComment: string
}

export type SeedlotReviewGeoInformationDto = MeanGeomDataType & {
  effectivePopulationSize: number
}

export type TscSeedlotEditPayloadType = SeedlotAClassSubmitType & {
  applicantAndSeedlotInfo: SeedlotPatchPayloadType,
  seedlotReviewSeedPlanZones: SeedPlanZoneDto[],
  seedlotReviewElevationLatLong: SeedlotReviewElevationLatLongDto,
  seedlotReviewGeneticWorth: GeneticTrait[],
  seedlotReviewGeoInformation: SeedlotReviewGeoInformationDto
}

export type SeedlotProgressPayloadType = {
  allStepData: AllStepData,
  progressStatus: ProgressIndicatorConfig,
  revisionCount: number
};

export type SeedlotAClassFullResponseType = {
  seedlotData: SeedlotAClassSubmitType,
  calculatedValues: Array<SeedlotCalculationsResultsType>,
  meanGeomSeedlot: MeanGeomDataType | null,
  meanGeomSmpMix: MeanGeomDataType | null
}

/**
 * An override accepted for a seedlot, at most one per type. The description is filled on read
 * and ignored on submit.
 */
export type SeedlotOverrideType = {
  overrideTypeCode: string,
  overrideTypeDescription?: string | null,
  overrideComment: string
};

export type SeedlotBClassSubmitType = {
  seedlotFormCollectionDto: BClassCollectionFormSubmitType,
  seedlotFormOwnershipDtoList: Array<SingleOwnerFormSubmitType>,
  seedlotFormInterimDto: InterimFormSubmitType,
  seedlotFormExtractionDto: ExtractionFormSubmitType,
  aouSpzList?: SeedPlanZoneDto[],
  // The overrides the seedlot should have; others are removed. Left out, they stay as they are.
  overrides?: SeedlotOverrideType[] | null
}

export type SeedlotBClassProgressPayloadType = {
  allStepData: Record<string, unknown>,
  progressStatus: Record<string, unknown>,
  revisionCount: number
};

export type SeedlotBClassFullFormType = {
  collectionStep: BClassCollectionFormSubmitType,
  ownershipStep: Array<SingleOwnerFormSubmitType>,
  interimStep: InterimFormSubmitType,
  extractionStep: ExtractionFormSubmitType,
  collectionGeometry?: unknown,
  aouSpzList?: SeedPlanZoneDto[],
  overrides?: SeedlotOverrideType[]
};
