package ca.bc.gov.oracleapi.endpoint;

import ca.bc.gov.oracleapi.config.SparLog;
import ca.bc.gov.oracleapi.dto.CodeDescriptionDto;
import ca.bc.gov.oracleapi.mapper.CodeDescriptionMapper;
import ca.bc.gov.oracleapi.repository.SeedCoastAreaRepository;
import ca.bc.gov.oracleapi.security.RoleAccessConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** This class exposes seed coast area code table resources API. */
@RestController
@RequestMapping("/api/seed-coast-areas")
@Tag(name = "seedCoastAreas", description = "Resource to retrieve Seed Coast Area codes")
public class SeedCoastAreaEndpoint {

  private final SeedCoastAreaRepository seedCoastAreaRepository;
  private final CodeDescriptionMapper codeDescriptionMapper;

  SeedCoastAreaEndpoint(
      SeedCoastAreaRepository seedCoastAreaRepository,
      CodeDescriptionMapper codeDescriptionMapper) {
    this.seedCoastAreaRepository = seedCoastAreaRepository;
    this.codeDescriptionMapper = codeDescriptionMapper;
  }

  /**
   * Retrieve seed coast areas: only valid ones by default, or every one when asked.
   *
   * @param includeExpired true to also return expired and not-yet-effective areas
   * @return A list of {@link CodeDescriptionDto} with all found result.
   */
  @GetMapping(produces = "application/json")
  @Operation(
      summary = "Retrieve seed coast areas",
      description =
          "By default, retrieve all valid (non expired) seed coast areas based on effectiveDate "
              + "and expiryDate, where 'today >= effectiveDate' and 'today < expiryDate'. "
              + "With includeExpired=true, retrieve every seed coast area, so historical "
              + "lots can still show their area's description.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description =
                "Returns the valid (non expired) seed coast areas, or every area with "
                    + "includeExpired=true",
            content =
                @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = CodeDescriptionDto.class))),
        @ApiResponse(
            responseCode = "401",
            description = "Access token is missing or invalid",
            content = @Content(schema = @Schema()))
      })
  @RoleAccessConfig({"SPAR_TSC_ADMIN", "SPAR_MINISTRY_ORCHARD", "SPAR_NONMINISTRY_ORCHARD"})
  public List<CodeDescriptionDto> getAllValidSeedCoastAreas(
      @Parameter(description = "Also return expired and not-yet-effective areas.")
          @RequestParam(name = "includeExpired", defaultValue = "false")
          boolean includeExpired) {
    SparLog.info("Fetching seed coast areas, includeExpired: {}", includeExpired);

    List<CodeDescriptionDto> resultList =
        includeExpired
            ? codeDescriptionMapper.toDtos(seedCoastAreaRepository.findAll())
            : seedCoastAreaRepository.findAllValid();
    SparLog.info("{} seed coast areas found.", resultList.size());

    return resultList;
  }
}
