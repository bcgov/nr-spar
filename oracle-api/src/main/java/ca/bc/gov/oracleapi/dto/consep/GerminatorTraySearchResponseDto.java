package ca.bc.gov.oracleapi.dto.consep;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Response row for germinator tray search results.
 */
@Schema(description = "Germinator tray search result")
public record GerminatorTraySearchResponseDto(
    @Schema(description = "Germinator tray ID", example = "1311")
    Integer germinatorTrayId,

    @Schema(description = "Activity type code", example = "G10")
    String activityTypeCd,

    @Schema(description = "Actual start date/time", example = "2025-03-12T00:00:00")
    LocalDateTime actualStartDate,

    @Schema(description = "Date created", example = "2025-03-11T15:26:00")
    LocalDateTime dateCreated,

    @Schema(description = "Revision count", example = "0")
    Long revisionCount,

    @Schema(description = "System tray number", example = "2")
    Integer systemTrayNo,

    @Schema(description = "Germinator ID", example = "4")
    String germinatorId,

    @Schema(description = "Earliest soak start across the tray's tests")
    LocalDateTime soakStartDate,

    @Schema(description = "Earliest soak end across the tray's tests")
    LocalDateTime soakEndDate,

    @Schema(description = "Earliest warm stratification start across the tray's tests")
    LocalDateTime warmStratStartDate,

    @Schema(description = "Earliest dryback start across the tray's tests")
    LocalDateTime drybackStartDate,

    @Schema(description = "Earliest stratification start across the tray's tests")
    LocalDateTime stratStartDate,

    @Schema(description = "Earliest germinator entry across the tray's tests")
    LocalDateTime germinatorEntry,

    @Schema(description = "Latest revised end date across the tray's tests")
    LocalDate revisedEndDate
) {

  /** Tray-only row (no contents/test dates). */
  public GerminatorTraySearchResponseDto(
      Integer germinatorTrayId, String activityTypeCd, LocalDateTime actualStartDate,
      LocalDateTime dateCreated, Long revisionCount, Integer systemTrayNo, String germinatorId) {
    this(germinatorTrayId, activityTypeCd, actualStartDate, dateCreated, revisionCount,
        systemTrayNo, germinatorId, null, null, null, null, null, null, null);
  }
}
