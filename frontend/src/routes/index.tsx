import React from 'react';
import { Navigate, RouteObject } from 'react-router-dom';

import ROUTES from './constants';
import { getStoredPath } from '../utils/PathUtils';
import { isSeedlotBEnabled } from '../config/features';

import Dashboard from '../views/Dashboard/dashboard';
import SeedlotDashboard from '../views/Seedlot/SeedlotDashboard';
import CreateAClass from '../views/Seedlot/CreateAClass';
import CreateBClass from '../views/Seedlot/CreateBClass';
import EditAClassApplication from '../views/Seedlot/EditAClassApplication';
import MySeedlots from '../views/Seedlot/MySeedlots';
import SeedlotCreatedFeedback from '../views/Seedlot/SeedlotCreatedFeedback';
import SeedlotDetails from '../views/Seedlot/SeedlotDetails';
import SeedlotReview from '../views/Seedlot/SeedlotReview';
import SeedlotReviewClassB from '../views/Seedlot/SeedlotReviewClassB';
import SeedlotRegFormClassA from '../views/Seedlot/SeedlotRegFormClassA';
import SeedlotRegFormClassB from '../views/Seedlot/SeedlotRegFormClassB';
import SeedlotMap from '../views/Seedlot/SeedlotMap';
import ReviewSeedlots from '../views/Seedlot/ReviewSeedlots';
import FourOhThree from '../views/ErrorViews/FourOhThree';
import FavouriteActivities from '../views/CONSEP/FavouriteActivity';
import MoistureContent from '../views/CONSEP/TestingActivities/MoistureContent';
import PurityContent from '../views/CONSEP/TestingActivities/PurityContent';
import TestSearch from '../views/CONSEP/TestingActivities/TestSearch';
import GermTraySearch from '../views/CONSEP/TestingActivities/GerminatorTray/GermTraySearch';
import MaintainGermTray from '../views/CONSEP/TestingActivities/GerminatorTray/MaintainGermTray';
import GerminationContent from '../views/CONSEP/TestingActivities/GerminationContent';

// Dropped rather than redirected so an unmatched path yields the app's normal
// "route not found" behaviour when B-class is turned off.
const bClassRoutes: Array<RouteObject> = [
  {
    path: ROUTES.SEEDLOTS_B_CLASS_CREATION,
    element: (
      <CreateBClass />
    )
  },
  {
    path: ROUTES.SEEDLOT_B_CLASS_REGISTRATION,
    element: (
      <SeedlotRegFormClassB />
    )
  },
  {
    path: ROUTES.SEEDLOT_B_CLASS_REVIEW,
    element: (
      <SeedlotReviewClassB />
    )
  },
  {
    // The applicant editor is class-aware, so B-class reuses it under its own path.
    path: ROUTES.SEEDLOT_B_CLASS_EDIT,
    element: (
      <EditAClassApplication />
    )
  },
  {
    // Only the B-class collection step opens the collection-area map.
    path: ROUTES.SEEDLOT_MAP,
    element: (
      <SeedlotMap />
    )
  }
];

/**
 * The route table for a given B-class flag value. Exported so tests can check
 * both states without re-importing every view.
 */
export const buildRoutes = (seedlotBEnabled: boolean): Array<RouteObject> => [
  // Ensures that root paths get redirected to
  // dashboard, when user is logged in
  {
    path: ROUTES.ROOT,
    element: (
      <Navigate to={getStoredPath()} replace />
    )
  },
  // Same for the login path
  {
    path: ROUTES.LOGIN,
    element: (
      <Navigate to={ROUTES.DASHBOARD} replace />
    )
  },
  {
    path: ROUTES.DASHBOARD,
    element: (
      <Dashboard />
    )
  },
  {
    path: ROUTES.SEEDLOTS,
    element: (
      <SeedlotDashboard />
    )
  },
  {
    path: ROUTES.SEEDLOTS_A_CLASS_CREATION,
    element: (
      <CreateAClass />
    )
  },
  {
    path: ROUTES.SEEDLOT_CREATION_SUCCESS,
    element: (
      <SeedlotCreatedFeedback />
    )
  },
  {
    path: ROUTES.SEEDLOT_DETAILS,
    element: (
      <SeedlotDetails />
    )
  },
  {
    path: ROUTES.SEEDLOT_A_CLASS_REGISTRATION,
    element: (
      <SeedlotRegFormClassA />
    )
  },
  {
    path: ROUTES.SEEDLOT_A_CLASS_EDIT,
    element: (
      <EditAClassApplication />
    )
  },
  {
    path: ROUTES.MY_SEEDLOTS,
    element: (
      <MySeedlots />
    )
  },
  {
    path: ROUTES.SEEDLOT_A_CLASS_REVIEW,
    element: (
      <SeedlotReview />
    )
  },
  {
    path: ROUTES.TSC_SEEDLOTS_TABLE,
    element: (
      <ReviewSeedlots />
    )
  },
  {
    path: ROUTES.FOUR_OH_THREE,
    element: (
      <FourOhThree />
    )
  },
  {
    path: ROUTES.CONSEP_FAVOURITE_ACTIVITIES,
    element: (
      <FavouriteActivities />
    )
  },
  {
    path: ROUTES.MANUAL_MOISTURE_CONTENT,
    element: (
      <MoistureContent />
    )
  },
  {
    path: ROUTES.MANUAL_PURITY_CONTENT,
    element: (
      <PurityContent />
    )
  },
  {
    path: ROUTES.GERMINATION_TEST_RESULT,
    element: (
      <GerminationContent />
    )
  },
  {
    path: ROUTES.TESTING_ACTIVITIES_LIST,
    element: (
      <TestSearch />
    )
  },
  {
    path: ROUTES.GERMINATION_TRAY_SEARCH,
    element: (
      <GermTraySearch />
    )
  },
  {
    path: ROUTES.MAINTAIN_GERMINATION_TRAY_SCREEN,
    element: (
      <MaintainGermTray />
    )
  },
  ...(seedlotBEnabled ? bClassRoutes : [])
];

const BrowserRoutes = buildRoutes(isSeedlotBEnabled());

export default BrowserRoutes;
