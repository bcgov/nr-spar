import { env } from '../env';

const serverHost = env.VITE_SERVER_URL;

const oracleServerHost = env.VITE_ORACLE_SERVER_URL;

const ApiConfig = {
  /**
   * Backend API
   */
  favouriteActivities: `${serverHost}/api/favourite-activities`,

  geneticClasses: `${serverHost}/api/genetic-classes`,

  geneticWothList: `${serverHost}/api/genetic-worth`,

  methodsOfPayment: `${serverHost}/api/methods-of-payment`,

  orchards: `${serverHost}/api/orchards`,

  coneCollectionMethod: `${serverHost}/api/cone-collection-methods`,

  uploadConeAndPollen: `${serverHost}/api/seedlots/parent-trees-contribution/cone-pollen-count-table/upload`,

  uploadSMPMix: `${serverHost}/api/seedlots/parent-trees-contribution/smp-calculation-table/upload`,

  gameticMethodology: `${serverHost}/api/gametic-methodologies`,

  forestClient: `${serverHost}/api/forest-clients`,

  parentTreeValsCalc: `${serverHost}/api/parent-trees/calculate`,

  seedlotSources: `${serverHost}/api/seedlot-sources`,

  seedlots: `${serverHost}/api/seedlots`,

  orchardsVegCode: `${serverHost}/api/orchards/vegetation-codes`,

  tscAdmin: `${serverHost}/api/tsc-admin`,

  tscSeedlotEdit: `${serverHost}/api/tsc-admin/seedlots/{seedlotNumber}/edit`,

  tscSeedlotStatusUpdate: `${serverHost}/api/tsc-admin/seedlots/{seedlotNumber}/status/{status}`,

  searchCriteria: `${serverHost}/api/search-criteria`,

  /**
   * ORACLE API
   */
  vegetationCode: `${oracleServerHost}/api/vegetation-codes?page=0&perPage=500`,

  fundingSource: `${oracleServerHost}/api/funding-sources`,

  facilityTypes: `${oracleServerHost}/api/facility-types`,

  numberTreesCollected: `${oracleServerHost}/api/number-trees-collected`,

  captureMethods: `${oracleServerHost}/api/capture-methods`,

  becCatalogue: `${oracleServerHost}/api/bec-catalogue`,

  orgUnitDistricts: `${oracleServerHost}/api/org-unit-districts`,

  seedCoastAreas: `${oracleServerHost}/api/seed-coast-areas`,

  oracleOrchards: `${oracleServerHost}/api/orchards`,

  areaOfUseSpzList: `${oracleServerHost}/api/area-of-use/spz-list/vegetation-code`,

  parentTreeByVegCode: `${oracleServerHost}/api/parent-trees/vegetation-codes/{vegCode}`,

  seedlotFromOracleDbBySeedlotNumber: `${oracleServerHost}/api/seedlot/{seedlotNumber}`,

  moistureContent: `${oracleServerHost}/api/moisture-content-cone`,

  purityTest: `${oracleServerHost}/api/purity-tests`,

  searchTestActivities: `${oracleServerHost}/api/testing-activities`,

  cspRequests: `${oracleServerHost}/api/csp-requests`,

  testCodes: `${oracleServerHost}/api/test-codes`,

  activities: `${oracleServerHost}/api/activities`,

  requestSeedLotAndVegLot: `${oracleServerHost}/api/request-seedlot-and-veglot`,

  germinatorTrays: `${oracleServerHost}/api/germinator-trays`,

  germinationTests: `${oracleServerHost}/api/germination-tests`,

  germCounts: `${oracleServerHost}/api/germ-counts`,

  testReplicates: `${oracleServerHost}/api/test-replicates`
};

export default ApiConfig;
