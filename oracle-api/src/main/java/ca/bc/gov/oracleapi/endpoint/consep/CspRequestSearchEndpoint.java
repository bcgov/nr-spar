package ca.bc.gov.oracleapi.endpoint.consep;

import ca.bc.gov.oracleapi.dto.consep.CspRequestSearchResponseDto;
import ca.bc.gov.oracleapi.dto.consep.CspRequestView;
import ca.bc.gov.oracleapi.search.PageResponse;
import ca.bc.gov.oracleapi.search.SearchRequest;
import ca.bc.gov.oracleapi.security.RoleAccessConfig;
import ca.bc.gov.oracleapi.service.consep.CspRequestSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ProblemDetail;
import org.springframework.util.MimeTypeUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Standard paginated search over CONSEP cone and seed processing (CSP) requests. */
@RestController
@RequestMapping(path = "/api/csp-requests", produces = MimeTypeUtils.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Validated
@Tag(
    name = "CspRequestSearch",
    description = "Resource to search cone and seed processing requests.")
public class CspRequestSearchEndpoint {

  private final CspRequestSearchService cspRequestSearchService;

  /**
   * Searches CSP requests.
   *
   * @param view planned dates, actual dates, or one row per original owner
   * @param request filter, sort and paging
   * @return one page of results
   */
  @PostMapping(path = "/search", consumes = MimeTypeUtils.APPLICATION_JSON_VALUE)
  @Operation(
      summary = "Search cone and seed processing requests",
      description =
          """
          Standard search over the CNS10SEEDPLN, CNS10SEEDACT and CNS10SEEDACT_OWNERS views.
          Field names match the response attributes, e.g. reqId, seedlotSample, species,
          requestTypeSt, sprRqstStatusSt, requestYr, sparFundSrceSt, extrctCliNumber,
          priorityDt, coneSeedRcvdDt, registeredDt, extrctDt, blendedDt, testingCmpltDt,
          processDt. Filter by seedlot owner with the seedlotOwners child collection
          (clientNumber, clientLocnCode). Page size defaults to 20 (max 100); default sort is
          reqId, seedlotSample.
          """,
      responses = {
        @ApiResponse(responseCode = "200", description = "A page of matching CSP requests"),
        @ApiResponse(
            responseCode = "400",
            description = "Unknown field, disallowed operator or invalid value",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Access token is missing or invalid",
            content = @Content(schema = @Schema(implementation = Void.class)))
      })
  @RoleAccessConfig({"SPAR_TSC_SUBMITTER", "SPAR_TSC_SUPERVISOR"})
  public PageResponse<CspRequestSearchResponseDto> search(
      @Parameter(description = "PLANNED or ACTUAL dates per request, or OWNERS (actual dates)")
          @RequestParam(defaultValue = "ACTUAL")
          CspRequestView view,
      @Valid @RequestBody SearchRequest request) {
    return cspRequestSearchService.search(view, request);
  }
}
