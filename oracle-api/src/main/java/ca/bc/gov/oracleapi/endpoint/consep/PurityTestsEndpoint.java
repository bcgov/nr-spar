package ca.bc.gov.oracleapi.endpoint.consep;

import ca.bc.gov.oracleapi.config.SparLog;
import ca.bc.gov.oracleapi.dto.consep.PurityAutosaveFormDto;
import ca.bc.gov.oracleapi.dto.consep.PurityDebrisDto;
import ca.bc.gov.oracleapi.dto.consep.PurityDebrisFormDto;
import ca.bc.gov.oracleapi.dto.consep.PurityTestDto;
import ca.bc.gov.oracleapi.entity.consep.ActivityEntity;
import ca.bc.gov.oracleapi.response.ActivityMutationResult;
import ca.bc.gov.oracleapi.response.EditConflictResponse;
import ca.bc.gov.oracleapi.security.RoleAccessConfig;
import ca.bc.gov.oracleapi.service.consep.ActivityService;
import ca.bc.gov.oracleapi.service.consep.PurityTestService;
import ca.bc.gov.oracleapi.service.consep.TestResultService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** This class exposes purity tests resources API. */
@RestController
@RequestMapping("/api/purity-tests")
@Tag(
    name = "PurityTests",
    description = "Resource to retrieve Purity Tests data.")
public class PurityTestsEndpoint {

  private PurityTestService purityTestService;

  private ActivityService activityService;

  private TestResultService testResultService;

  PurityTestsEndpoint(
      PurityTestService purityTestService,
      ActivityService activityService,
      TestResultService testResultService
  ) {
    this.purityTestService = purityTestService;
    this.activityService = activityService;
    this.testResultService = testResultService;
  }

  /**
  * Retrieve a information related to a single purity test.
  *
  * @param riaKey An id for the tables in this request.
  * @return A {@link PurityTestDto} with all the necessary information.
  */
  @GetMapping("/{riaKey}")
  @Operation(
      summary = "Get a purity test data given a riaKey",
      description = "Retrieve a purity test object that is under a riaKey.")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = """
          Successfully returned purity test data under a riaKey, an empty
          object is returned if nothing is found.
      """),
      @ApiResponse(
        responseCode = "401",
        description = "Access token is missing or invalid",
        content =
            @Content(
                schema = @Schema(implementation = Void.class))),
      @ApiResponse(
        responseCode = "404",
        content =
            @Content(
                schema = @Schema(hidden = true)))
  })
  @RoleAccessConfig({ "SPAR_TSC_SUBMITTER", "SPAR_TSC_SUPERVISOR" })
  public Optional<PurityTestDto> getPurityTestByRiaKey(
      @PathVariable
      @Parameter(
          name = "riaKey",
          in = ParameterIn.PATH,
          description = "The ria key.",
          required = true)
      BigDecimal riaKey) {

    SparLog.info("Received request to fetch purity test data for key: {}", riaKey);

    return purityTestService.getPurityTestData(riaKey);
  }

  /**
   * Auto save the activity record and the replicates together, under the activity's
   * optimistic lock.
   *
   * @param riaKey The identifier for the purity test data.
   * @param dto The activity record (with the updateTimestamp the client read) and replicates.
   * @return the {@link ActivityEntity} updated, carrying the new updateTimestamp
   */
  @PutMapping(value = "/{riaKey}", consumes = "application/json", produces = "application/json")
  @Operation(
      summary = "Auto save the activity record and replicates",
      description = "Updates the activity fields and upserts the replicates in one transaction."
  )
  @ApiResponses(
      value = {
          @ApiResponse(responseCode = "200", description = "Successfully saved"),
          @ApiResponse(responseCode = "400", description = "Invalid object"),
          @ApiResponse(responseCode = "404", description = "Activity entry not found"),
          @ApiResponse(responseCode = "409",
              description = "Activity was modified by another user (stale update timestamp)")
      })
  @RoleAccessConfig({ "SPAR_TSC_SUBMITTER", "SPAR_TSC_SUPERVISOR" })
  public ActivityEntity autosave(
      @Parameter(
          name = "riaKey",
          in = ParameterIn.PATH,
          description = "Identification key for purity test data",
          required = true)
      @PathVariable
      BigDecimal riaKey,
      @Valid
      @RequestBody PurityAutosaveFormDto dto) {
    return purityTestService.autosave(riaKey, dto);
  }

  /**
  * Validate purity tests data.
  *
  * @param riaKey The identifier for the test activities related data.
  * @throws Exception if the table doesn't match the format.
  */
  @GetMapping(path = "/validate/{riaKey}")
  @ApiResponses(value = {
      @ApiResponse(
          responseCode = "200",
          description = """
              Successfully validated purity tests data.
          """),
      @ApiResponse(
          responseCode = "401",
          description = "Access token is missing or invalid",
          content =
              @Content(
                  schema = @Schema(implementation = Void.class))),
      @ApiResponse(
          responseCode = "404",
          content =
              @Content(
                  schema = @Schema(hidden = true)))
  })
  @RoleAccessConfig({ "SPAR_TSC_SUBMITTER", "SPAR_TSC_SUPERVISOR" })
  public void validatePurityTestData(
      @PathVariable
      @Parameter(
          name = "riaKey",
          in = ParameterIn.PATH,
          description = "The ria key.",
          required = true)
      BigDecimal riaKey) throws Exception {
    try {
      Optional<PurityTestDto> purityContent = purityTestService
            .getPurityTestData(riaKey);

      if (purityContent.isEmpty()) {
        throw new ResponseStatusException(
          HttpStatus.NOT_FOUND,
          "No data found for given RIA_KEY");
      }

      purityTestService.validatePurityReplicateData(
          purityContent.get().replicatesList());

      ActivityEntity activityData = new ActivityEntity();
      activityData.setActualBeginDateTime(purityContent.get().actualBeginDateTime());
      activityData.setActualEndDateTime(purityContent.get().actualEndDateTime());
      activityData.setTestCategoryCode(purityContent.get().testCategoryCode());

      activityService.validateActivityData(activityData);
      testResultService.updateTestResultStatusToCompleted(riaKey);

    } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
    }
  }

  /**
  * Accept purity test data.
  *
  * @param riaKey The identifier for the test activities related data.
  * @throws Exception if the table doesn't match the format.
  */
  @GetMapping(path = "/accept/{riaKey}")
  @ApiResponses(value = {
      @ApiResponse(
          responseCode = "200",
          description = """
              Successfully accepted purity test data.
          """),
      @ApiResponse(
          responseCode = "401",
          description = "Access token is missing or invalid",
          content =
              @Content(
                  schema = @Schema(implementation = Void.class))),
      @ApiResponse(
          responseCode = "404",
          content =
              @Content(
                  schema = @Schema(hidden = true)))
  })
  @RoleAccessConfig({ "SPAR_TSC_SUBMITTER", "SPAR_TSC_SUPERVISOR" })
  public void acceptPurityTestData(
      @PathVariable
      @Parameter(
          name = "riaKey",
          in = ParameterIn.PATH,
          description = "The ria key.",
          required = true)
      BigDecimal riaKey) throws Exception {

    try {
      testResultService.acceptTestResult(riaKey);
    } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
    }
  }

  /**
   * Delete a single replicate entry.
   *
   * @param riaKey The identifier for the testing activities data.
   * @param replicateNumber The replicate number to be deleted.
   */
  @DeleteMapping(value = "/{riaKey}/{replicateNumber}", produces = "application/json")
  @Operation(
      summary = "Delete a single replicate entry",
      description = "Removes a replicate entry from the database using its identifiers.")
  @ApiResponses(value = {
      @ApiResponse(
          responseCode = "200",
          description = "The replicate entry was successfully deleted",
          headers = @Header(
              name = ActivityMutationResult.UPDATE_TIMESTAMP_HEADER,
              description = "Updated activity version; send it with the next edit",
              schema = @Schema(type = "string", example = "2024-05-01T10:20:30.123456")),
          content =
              @Content(
                   schema = @Schema(implementation = Void.class))),
      @ApiResponse(
          responseCode = "401",
          description = "Access token is missing or invalid",
          content =
              @Content(
                  schema = @Schema(implementation = Void.class))),
      @ApiResponse(
          responseCode = "404",
          description = "The replicate entry was not found",
          content =
              @Content(
                  schema = @Schema(implementation = Void.class))),
      @ApiResponse(
          responseCode = "409",
          description = "Edit conflict: the record changed since updateTimestamp was read",
          content =
              @Content(
                  schema = @Schema(implementation = EditConflictResponse.class)))
  })
  @RoleAccessConfig({ "SPAR_TSC_SUBMITTER", "SPAR_TSC_SUPERVISOR" })
  public ResponseEntity<Integer> deleteReplicate(
      @Parameter(
          name = "riaKey",
          in = ParameterIn.PATH,
          description = "Identification key for testing activities data",
          required = true)
      @PathVariable
      BigDecimal riaKey,
      @Parameter(
          name = "replicateNumber",
          in = ParameterIn.PATH,
          description = "Number of the replicate to delete",
          required = true)
      @PathVariable
          Integer replicateNumber,
      @Parameter(
          name = "updateTimestamp",
          in = ParameterIn.QUERY,
          description = "Activity timestamp last read; use an empty value for a null timestamp",
          required = true)
      @RequestParam(name = "updateTimestamp")
          String updateTimestamp) {
    return purityTestService.deleteSinglePurityReplicate(
        riaKey, replicateNumber, ActivityVersionParameter.parse(updateTimestamp))
        .toResponseEntity();
  }

  /**
   * Delete a multiple replicates entries.
   *
   * @param riaKey The identifier for the testing activities data.
   * @param replicateNumbers An array of numbers with replicate numbers to be deleted.
   */
  @DeleteMapping(value = "/{riaKey}/replicates", produces = "application/json")
  @Operation(
      summary = "Delete replicate entries in bulk",
      description = "Removes multiple replicate entries from the database using their identifiers.")
  @ApiResponses(value = {
    @ApiResponse(
          responseCode = "200",
          description = "The replicate entry was successfully deleted",
          headers = @Header(
              name = ActivityMutationResult.UPDATE_TIMESTAMP_HEADER,
              description = "Updated activity version; send it with the next edit",
              schema = @Schema(type = "string", example = "2024-05-01T10:20:30.123456")),
          content =
              @Content(
                  schema = @Schema(implementation = Void.class))),
    @ApiResponse(
          responseCode = "401",
          description = "Access token is missing or invalid",
          content =
              @Content(
                  schema = @Schema(implementation = Void.class))),
    @ApiResponse(
          responseCode = "404",
          description = "The replicate entry was not found",
          content =
              @Content(
                  schema = @Schema(implementation = Void.class))),
    @ApiResponse(
          responseCode = "409",
          description = "Edit conflict: the record changed since updateTimestamp was read",
          content =
              @Content(
                  schema = @Schema(implementation = EditConflictResponse.class)))
  })
  @RoleAccessConfig({ "SPAR_TSC_SUBMITTER", "SPAR_TSC_SUPERVISOR" })
    public ResponseEntity<List<Integer>> deleteReplicates(
        @Parameter(
            name = "riaKey",
            in = ParameterIn.PATH,
            description = "Identification key for testing activities data",
            required = true)
        @PathVariable
        BigDecimal riaKey,
        
        @Parameter(
            name = "ids",
            in = ParameterIn.QUERY,
            description = "List of replicate numbers to delete",
            required = true)
        @RequestParam(name = "ids") List<Integer> replicateNumbers,
        @Parameter(
            name = "updateTimestamp",
            in = ParameterIn.QUERY,
            description = "Activity timestamp last read; use an empty value for a null timestamp",
            required = true)
        @RequestParam(name = "updateTimestamp")
            String updateTimestamp) {
    return purityTestService.deletePurityReplicates(
        riaKey, replicateNumbers, ActivityVersionParameter.parse(updateTimestamp))
        .toResponseEntity();
  }

  /**
   * Updates purity debris entities.
   *
   * @param riaKey The identifier for the test activities related data.
   * @param debrisFormDtos A list of {@link PurityDebrisFormDto} containing the new values.
   * @return the {@link PurityDebrisDto} updated
   */
  @PatchMapping(
      value = "/debris/{riaKey}",
      consumes = "application/json",
      produces = "application/json")
  @Operation(
      summary = "Update the fields of a debris entity",
      description = "Updates a debris."
  )
  @ApiResponses(
      value = {
          @ApiResponse(
              responseCode = "200",
              description = "Field successfully updated",
              headers = @Header(
                  name = ActivityMutationResult.UPDATE_TIMESTAMP_HEADER,
                  description = "Updated activity version; send it with the next edit",
                  schema = @Schema(type = "string", example = "2024-05-01T10:20:30.123456"))),
          @ApiResponse(responseCode = "400", description = "Invalid object"),
          @ApiResponse(responseCode = "404", description = "Replicate not found"),
          @ApiResponse(
              responseCode = "409",
              description = "Edit conflict: the record changed since updateTimestamp was read",
              content = @Content(schema = @Schema(implementation = EditConflictResponse.class)))
      })
  @RoleAccessConfig({ "SPAR_TSC_SUBMITTER", "SPAR_TSC_SUPERVISOR" })
  public ResponseEntity<List<PurityDebrisDto>> updateDebrisField(
      @Parameter(
          name = "riaKey",
          in = ParameterIn.PATH,
          description = "Identification key for test activity data",
          required = true)
      @PathVariable
      BigDecimal riaKey,
      @Valid
      @RequestBody
      List<PurityDebrisFormDto> debrisFormDtos,
      @Parameter(
          name = "updateTimestamp",
          in = ParameterIn.QUERY,
          description = "Activity timestamp last read; use an empty value for a null timestamp",
          required = true)
      @RequestParam(name = "updateTimestamp")
          String updateTimestamp) {

    return purityTestService.updateDebris(
        riaKey, debrisFormDtos, ActivityVersionParameter.parse(updateTimestamp))
        .toResponseEntity();
  }

  /**
   * Delete a single debris entry.
   *
   * @param riaKey          The identifier for the testing activities data.
   * @param replicateNumber The replicate number of the debris to be deleted.
   * @param debrisRank      The rank of the debris to be deleted
   */
  @DeleteMapping(
      value = "/debris/{riaKey}/{replicateNumber}/{debrisRank}",
      produces = "application/json")
  @Operation(
      summary = "Delete a single debris entry",
      description = "Removes a debris entry from the database using its identifiers.")
  @ApiResponses(value = {
      @ApiResponse(
          responseCode = "200",
          description = "The debris entry was successfully deleted",
          headers = @Header(
              name = ActivityMutationResult.UPDATE_TIMESTAMP_HEADER,
              description = "Updated activity version; send it with the next edit",
              schema = @Schema(type = "string", example = "2024-05-01T10:20:30.123456")),
          content =
              @Content(
                   schema = @Schema(implementation = Void.class))),
      @ApiResponse(
          responseCode = "401",
          description = "Access token is missing or invalid",
          content =
              @Content(
                  schema = @Schema(implementation = Void.class))),
      @ApiResponse(
          responseCode = "404",
          description = "The debris entry was not found",
          content =
              @Content(
                  schema = @Schema(implementation = Void.class))),
      @ApiResponse(
          responseCode = "409",
          description = "Edit conflict: the record changed since updateTimestamp was read",
          content =
              @Content(
                  schema = @Schema(implementation = EditConflictResponse.class)))
  })
  @RoleAccessConfig({ "SPAR_TSC_SUBMITTER", "SPAR_TSC_SUPERVISOR" })
  public ResponseEntity<List<PurityDebrisDto>> deleteDebris(
      @Parameter(
          name = "riaKey",
          in = ParameterIn.PATH,
          description = "Identification key for testing activities data",
          required = true)
      @PathVariable
      BigDecimal riaKey,
      @Parameter(
          name = "replicateNumber",
          in = ParameterIn.PATH,
          description = "Number of the replicate the debris is assigned to",
          required = true)
      @PathVariable
          Integer replicateNumber,
      @Parameter(
          name = "debrisRank",
          in = ParameterIn.PATH,
          description = "Rank of the debris to be deleted",
          required = true)
      @PathVariable
          Integer debrisRank,
      @Parameter(
          name = "updateTimestamp",
          in = ParameterIn.QUERY,
          description = "Activity timestamp last read; use an empty value for a null timestamp",
          required = true)
      @RequestParam(name = "updateTimestamp")
          String updateTimestamp) {
    return purityTestService.deletePurityDebris(
        riaKey, replicateNumber, debrisRank, ActivityVersionParameter.parse(updateTimestamp))
        .toResponseEntity();
  }
}
