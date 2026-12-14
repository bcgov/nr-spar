package ca.bc.gov.oracleapi.dto.consep;

import io.swagger.v3.oas.annotations.media.Schema;

/** Which rows and dates the CSP request search returns. */
@Schema(description = "CSP request search view")
public enum CspRequestView {
  /** One row per request seedlot, planned completion dates. */
  PLANNED,
  /** One row per request seedlot, actual completion dates. */
  ACTUAL,
  /** One row per original owner of the seedlot, prorated quantities, actual dates. */
  OWNERS
}
