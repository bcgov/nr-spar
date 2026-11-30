package ca.bc.gov.oracleapi.endpoint.consep;

import ca.bc.gov.oracleapi.config.SparLog;
import ca.bc.gov.oracleapi.dto.consep.MccAutosaveFormDto;
import ca.bc.gov.oracleapi.dto.consep.MoistureContentConesDto;
import ca.bc.gov.oracleapi.entity.consep.ActivityEntity;
import ca.bc.gov.oracleapi.response.ActivityMutationResult;
import ca.bc.gov.oracleapi.response.EditConflictResponse;
import ca.bc.gov.oracleapi.security.RoleAccessConfig;
import ca.bc.gov.oracleapi.service.consep.ActivityService;
import ca.bc.gov.oracleapi.service.consep.MoistureContentService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** This class exposes moisture content cones resources API. */
@RestController
@RequestMapping("/api/moisture-content-cone")
@Tag(
    name = "MoistureContentCones",
    description = "Resource to retrieve Moisture Content Cones data.")
public class MoistureContentConesEndpoint {

  private MoistureContentService moistureContentService;

  private ActivityService activityService;

  private TestResultService testResultService;

  MoistureContentConesEndpoint(
      MoistureContentService moistureContentService,
      ActivityService activityService,
      TestResultService testResultService
  ) {
    this.moistureContentService = moistureContentService;
    this.activityService = activityService;
    this.testResultService = testResultService;
  }

  /**
  * Retrieve a information related to the moisture content cone.
  *
  * @param riaKey An id for the tables in this request.
  * @return A {@link MoistureContentConesDto} with all the necessary information.
  */
  @GetMapping("/{riaKey}")
  @Operation(
      summary = "Get a moisture content cone data given a riaKey",
      description = "Retrieve a moisture content cone object that is under a riaKey.")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = """
          Successfully returned moisture content cone data under a riaKey, an empty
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
  public Optional<MoistureContentConesDto> getMccByRiaKey(
      @PathVariable
      @Parameter(
          name = "riaKey",
          in = ParameterIn.PATH,
          description = "The ria key.",
          required = true)
      BigDecimal riaKey) {

    SparLog.info("Received request to fetch MCC data for key: {}", riaKey);

    return moistureContentService.getMoistureConeContentData(riaKey);
  }

  /**
   * Auto save the activity record and the replicates together, under the activity's
   * optimistic lock.
   *
   * @param riaKey The identifier for the MCC data.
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
          description = "Identification key for MCC data",
          required = true)
      @PathVariable
      BigDecimal riaKey,
      @Valid
      @RequestBody MccAutosaveFormDto dto) {
    return moistureContentService.autosave(riaKey, dto);
  }

  /**
  * Validate moisture content cones data.
  *
  * @throws Exception if the table doesn't match the format.
  */
  @GetMapping(path = "/validate/{riaKey}")
  @ApiResponses(value = {
      @ApiResponse(
          responseCode = "200",
          description = """
              Successfully validated moisture content cones data.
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
  public void validateMoistureContentData(
      @PathVariable
      @Parameter(
          name = "riaKey",
          in = ParameterIn.PATH,
          description = "The ria key.",
          required = true)
      BigDecimal riaKey) throws Exception {
    try {
      Optional<MoistureContentConesDto> moistureContent = moistureContentService
            .getMoistureConeContentData(riaKey);

      if (moistureContent.isEmpty()) {
        throw new ResponseStatusException(
          HttpStatus.NOT_FOUND,
          "No data found for given RIA_KEY");
      }

      moistureContentService.validateMoistureConeContentData(
          moistureContent.get().replicatesList());

      ActivityEntity activityData = new ActivityEntity();
      activityData.setActualBeginDateTime(moistureContent.get().actualBeginDateTime());
      activityData.setActualEndDateTime(moistureContent.get().actualEndDateTime());
      activityData.setTestCategoryCode(moistureContent.get().testCategoryCode());
      
      activityService.validateActivityData(activityData);
      testResultService.updateTestResultStatusToCompleted(riaKey);

    } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
    }
  }

  /**
  * Accept moisture content cones data.
  *
  */
  @GetMapping(path = "/accept/{riaKey}")
  @ApiResponses(value = {
      @ApiResponse(
          responseCode = "200",
          description = """
              Successfully accepted moisture content cones data.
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
  public void acceptMoistureContentData(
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
   * @param riaKey The identifier for the MCC-related data.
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
  public ResponseEntity<MoistureContentConesDto> deleteReplicate(
      @Parameter(
          name = "riaKey",
          in = ParameterIn.PATH,
          description = "Identification key for MCC data",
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
    ActivityMutationResult<Optional<MoistureContentConesDto>> result =
        moistureContentService.deleteMccReplicate(
            riaKey, replicateNumber, ActivityVersionParameter.parse(updateTimestamp));
    return result.toResponseEntity(result.body().orElse(null));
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
            description = "Identification key for MCC data",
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
    return moistureContentService.deleteMccReplicates(
        riaKey, replicateNumbers, ActivityVersionParameter.parse(updateTimestamp))
        .toResponseEntity();
  }

  /**
   * Calculate the average of a list of numbers.
   *
   * @param mcValueArray A list of numbers to calculate the average.
   * @return The calculated average.
   */
  @PostMapping(value = "/{riaKey}/calculate-average", produces = "application/json")
  @Operation(
      summary = "Calculate the average of a list of numbers",
      description = "Given a list of numbers, calculates and returns the average.")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Successfully calculated the average"),
      @ApiResponse(responseCode = "400", description = "Invalid input data"),
      @ApiResponse(responseCode = "500", description = "Internal server error")
  })
  @RoleAccessConfig({ "SPAR_TSC_SUBMITTER", "SPAR_TSC_SUPERVISOR" })
  public ResponseEntity<Double> calculateAverage(
        @Parameter(
            name = "riaKey",
            in = ParameterIn.PATH,
            description = "Identification key for MCC data",
            required = true)
        @PathVariable
        BigDecimal riaKey,
        @RequestBody List<Double> mcValueArray) {
    try {
      if (mcValueArray == null || mcValueArray.isEmpty()) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "MC Value Array cannot be null or empty."
            );
      }
      double average = moistureContentService.calculateAverage(riaKey, mcValueArray);
      return ResponseEntity.status(HttpStatus.OK).body(average);
    } catch (IllegalArgumentException e) {
      SparLog.error("Invalid input for calculateAverage: {}", e.getMessage(), e);
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Invalid input: " + e.getMessage(),
          e
      );

    } catch (Exception e) {
      SparLog.error("Unexpected error in calculateAverage: {}", e.getMessage(), e);
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR,
          "An unexpected error occurred: " + e.getMessage(),
          e
      );
    }
  }
}
