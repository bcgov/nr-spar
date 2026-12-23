package ca.bc.gov.oracleapi.dto.consep;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Search parameters for germ tray search screen. */
@Schema(description = "Search parameters for germ tray search")
public record GerminatorTraySearchRequestDto(
    @Schema(description = "Germinator tray IDs (max 4)")
        @Size(max = 4, message = "At most 4 tray IDs can be searched")
        List<@Min(1) @Max(99999) Integer> germinatorTrayIds,
    @Schema(description = "Test types (tray activity type codes)") List<String> testTypes,
    @Schema(description = "Standard activity IDs") List<String> activityIds,
    @Schema(description = "Seedlot number (5 digits) or family lot", example = "30350")
        @Pattern(
            regexp = "^\\s*(?:\\d{5}|F[A-Za-z0-9]{1,12})\\s*$",
            message = "Enter a 5-digit seedlot number or a valid family lot")
        String seedlotOrFamilyLot,
    @Schema(
            description = "Request ID (11 chars) or request item (12 chars)",
            example = "TST20250025B")
        @Pattern(
            regexp = "^\\s*[A-Za-z0-9]{11,12}\\s*$",
            message = "Request ID/request item must be 11 or 12 alphanumeric characters")
        String requestIdOrItem,
    @Schema(description = "Species (vegetation state)") String species,
    @Schema(description = "Request type") String requestType,
    @Schema(description = "Actual start date from (inclusive)") LocalDate actualStartDateFrom,
    @Schema(description = "Actual start date to (inclusive)") LocalDate actualStartDateTo,
    @Schema(description = "Germinator entry from (inclusive)") LocalDate germinatorEntryFrom,
    @Schema(description = "Germinator entry to (inclusive)") LocalDate germinatorEntryTo,
    @Schema(description = "Dryback start from (inclusive)") LocalDate drybackFrom,
    @Schema(description = "Dryback start to (inclusive)") LocalDate drybackTo,
    @Schema(description = "Stratification start from (inclusive)") LocalDate stratStartFrom,
    @Schema(description = "Stratification start to (inclusive)") LocalDate stratStartTo
) {

  /** Seedlot / request-item only search. */
  public GerminatorTraySearchRequestDto(String seedlotOrFamilyLot, String requestIdOrItem) {
    this(null, null, null, seedlotOrFamilyLot, requestIdOrItem, null, null, null, null, null, null,
        null, null, null, null);
  }
}
