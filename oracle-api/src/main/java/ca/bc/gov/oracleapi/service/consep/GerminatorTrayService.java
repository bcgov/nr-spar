package ca.bc.gov.oracleapi.service.consep;

import ca.bc.gov.oracleapi.config.SparLog;
import ca.bc.gov.oracleapi.dto.consep.GerminatorIdAssignResponseDto;
import ca.bc.gov.oracleapi.dto.consep.GerminatorTrayContentsDto;
import ca.bc.gov.oracleapi.dto.consep.GerminatorTrayDeleteContentDto;
import ca.bc.gov.oracleapi.dto.consep.GerminatorTraySearchRequestDto;
import ca.bc.gov.oracleapi.dto.consep.GerminatorTraySearchResponseDto;
import ca.bc.gov.oracleapi.entity.consep.GerminationTrayContentsEntity;
import ca.bc.gov.oracleapi.entity.consep.TestResultEntity;
import ca.bc.gov.oracleapi.exception.EditConflictException;
import ca.bc.gov.oracleapi.repository.consep.ActivityRepository;
import ca.bc.gov.oracleapi.repository.consep.GerminationTrayContentsRepository;
import ca.bc.gov.oracleapi.repository.consep.GerminatorTrayRepository;
import ca.bc.gov.oracleapi.repository.consep.TestResultRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** The class for Germinator Tray service. */
@Service
@RequiredArgsConstructor
public class GerminatorTrayService {

  /** Message shown when optimistic concurrency check fails (0 rows affected). */
  public static final String RESELECT_MESSAGE =
      "Please reselect. Data updated by another user.";

  private final GerminatorTrayRepository germinatorTrayRepository;
  private final TestResultRepository testResultRepository;
  private final ActivityRepository activityRepository;
  private final GerminationTrayContentsRepository germinationTrayContentsRepository;

  /** Most tray IDs one load may ask for. */
  public static final int MAX_TRAY_IDS = 100;

  /**
   * Retrieve germinator trays by ID, e.g. the trays just created, so the maintain page can
   * reload them without navigation state.
   *
   * @param germinatorTrayIds the tray IDs (1 to {@link #MAX_TRAY_IDS}, duplicates ignored)
   * @return the trays that exist, in ID order
   * @throws ResponseStatusException 400 if no IDs or too many IDs are given
   */
  public List<GerminatorTraySearchResponseDto> getTraysByIds(List<Integer> germinatorTrayIds) {
    if (germinatorTrayIds == null || germinatorTrayIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "At least one germinator tray ID is required");
    }
    List<Integer> ids = germinatorTrayIds.stream().distinct().toList();
    if (ids.size() > MAX_TRAY_IDS) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "At most " + MAX_TRAY_IDS + " germinator tray IDs are allowed");
    }
    SparLog.info("Loading germinator trays {}", ids);
    return germinatorTrayRepository.findTraysByIds(ids);
  }

  /**
   * Assign a germinator ID to an existing germinator tray. Uses optimistic concurrency on the
   * tray's revision count: the update only applies if the revision count still matches the one
   * the caller read, and it increments the revision count.
   *
   * @param germinatorTrayId the ID of the germinator tray
   * @param germinatorId     the germinator ID to assign, leave it blank to unassign
   * @param revisionCount    the tray revision count the caller read
   * @return the tray ID, the germinator ID now stored and the new revision count
   * @throws ResponseStatusException 400 if an argument is null, 404 if the tray is not found,
   *         409 with RESELECT_MESSAGE if the tray was changed by another user
   */
  @Transactional(rollbackFor = ResponseStatusException.class)
  public GerminatorIdAssignResponseDto assignGerminatorIdToTray(
      Integer germinatorTrayId,
      String germinatorId,
      Long revisionCount
  ) {
    if (germinatorTrayId == null || germinatorId == null || revisionCount == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Germinator tray ID, germinator ID and revision count cannot be null");
    }

    String newId = germinatorId.isBlank() ? null : germinatorId;
    SparLog.info(
        "Setting germinator ID of tray {} to {} (revision {})",
        germinatorTrayId,
        newId,
        revisionCount
    );

    int rows = germinatorTrayRepository.updateGerminatorIdWhereRevisionMatches(
        germinatorTrayId, newId, revisionCount);
    if (rows == 0) {
      if (!germinatorTrayRepository.existsById(germinatorTrayId)) {
        throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "Germinator tray not found with ID: " + germinatorTrayId);
      }
      SparLog.info(
          "Germinator tray {} revision {} is stale; rejecting", germinatorTrayId, revisionCount);
      throw new EditConflictException(RESELECT_MESSAGE);
    }

    long newRevision = revisionCount + 1;
    SparLog.info(
        "Germinator ID for tray {} is now {} (revision {})",
        germinatorTrayId,
        newId,
        newRevision
    );
    return new GerminatorIdAssignResponseDto(germinatorTrayId, newId, newRevision);
  }

  /**
   * Remove a test from its tray: detach test, update parent activity timestamp.
   * If the tray has no tests left after removal, the tray is deleted, only if its revision count
   * still matches (so a tray another user just changed, e.g. its germinator ID, is not deleted).
   * Uses optimistic concurrency; if any DML affects 0 rows, throws and rolls back.
   *
   * @param germinatorTrayId         the tray the test is on (for validation and possible tray delete)
   * @param riaSkey                  the request item activity key of the test to remove
   * @param activityUpdateTimestamp  the current update_timestamp of the parent activity (optimistic lock)
   * @param revisionCount            the tray revision count the caller read (optimistic lock on the
   *                                 tray delete)
   * @throws ResponseStatusException 409 with RESELECT_MESSAGE if any update affects 0 rows
   */
  @Transactional(rollbackFor = ResponseStatusException.class)
  public void deleteTestFromTray(
      Integer germinatorTrayId,
      BigDecimal riaSkey,
      LocalDateTime activityUpdateTimestamp,
      Long revisionCount
  ) {
    if (germinatorTrayId == null || riaSkey == null || revisionCount == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Germinator tray ID, RIA key and revision count are required");
    }

    SparLog.info("Removing test {} from tray {}", riaSkey, germinatorTrayId);

    TestResultEntity testResult = testResultRepository.findById(riaSkey)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "Test not found for RIA_SKEY: " + riaSkey));
    if (!germinatorTrayId.equals(testResult.getGerminatorTrayId())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Test is not on the specified tray");
    }
    SparLog.info("Test {} is on tray {}", riaSkey, germinatorTrayId);

    detachTestAndTouchParent(riaSkey, activityUpdateTimestamp, germinatorTrayId);

    int remaining = testResultRepository.countByGerminatorTrayId(germinatorTrayId);
    if (remaining == 0) {
      // 0 rows: another user changed (or deleted) the tray; roll back the detach too.
      int deleteRows = germinatorTrayRepository.deleteByGerminatorTrayIdAndRevisionCount(
          germinatorTrayId, revisionCount);
      if (deleteRows == 0) {
        throw new EditConflictException(RESELECT_MESSAGE);
      }
      SparLog.info("Tray {} had 0 tests after removal; tray deleted", germinatorTrayId);
    }
  }

  /**
   * Delete a tray: detach all tests, update each parent activity timestamp, then delete the tray.
   * Uses optimistic concurrency with one timestamp per tray item; if any DML affects 0 rows,
   * throws and rolls back.
   *
   * @param germinatorTrayId the tray to delete
   * @param revisionCount the tray revision count the caller read (optimistic lock)
   * @param contents the tray contents with the current update_timestamp of each parent activity
   * @throws ResponseStatusException 404 if tray not found, 409 with RESELECT_MESSAGE if any
   *         DML affects 0 rows
   */
  @Transactional(rollbackFor = ResponseStatusException.class)
  public void deleteTray(
      Integer germinatorTrayId,
      Long revisionCount,
      List<GerminatorTrayDeleteContentDto> contents
  ) {
    if (germinatorTrayId == null || revisionCount == null || contents == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Germinator tray ID, revision count and contents are required");
    }

    if (!germinatorTrayRepository.existsById(germinatorTrayId)) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND,
          "Germinator tray not found with ID: " + germinatorTrayId);
    }

    List<BigDecimal> riaKeys = testResultRepository.findRiaKeysByGerminatorTrayId(germinatorTrayId);
    SparLog.info("Deleting tray {} with {} tests", germinatorTrayId, riaKeys.size());
    Map<BigDecimal, LocalDateTime> timestampsByRiaKey = getTimestampsByRiaKey(contents);
    if (!timestampsByRiaKey.keySet().equals(new HashSet<>(riaKeys))) {
      throw new EditConflictException(RESELECT_MESSAGE);
    }

    for (BigDecimal riaKey : riaKeys.stream().sorted().toList()) {
      detachTestAndTouchParent(riaKey, timestampsByRiaKey.get(riaKey), germinatorTrayId);
    }

    // 0 rows here also means another user changed the tray (e.g. its germinator ID).
    int deleteRows = germinatorTrayRepository.deleteByGerminatorTrayIdAndRevisionCount(
        germinatorTrayId, revisionCount);
    if (deleteRows == 0) {
      throw new EditConflictException(RESELECT_MESSAGE);
    }
    SparLog.info("Tray {} deleted", germinatorTrayId);
  }

  private Map<BigDecimal, LocalDateTime> getTimestampsByRiaKey(
      List<GerminatorTrayDeleteContentDto> contents
  ) {
    Map<BigDecimal, LocalDateTime> timestampsByRiaKey = new HashMap<>();
    for (GerminatorTrayDeleteContentDto content : contents) {
      if (content.riaSkey() == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "RIA key is required for each tray content item");
      }
      if (timestampsByRiaKey.containsKey(content.riaSkey())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Duplicate RIA key in tray contents");
      }
      timestampsByRiaKey.put(content.riaSkey(), content.updateTimestamp());
    }
    return timestampsByRiaKey;
  }

  /**
   * Detach one test from its tray and update the parent activity's timestamp (optimistic lock).
   * Throws 409 if either DML affects 0 rows.
   */
  private void detachTestAndTouchParent(
      BigDecimal riaKey,
      LocalDateTime activityUpdateTimestamp,
      Integer germinatorTrayId
  ) {
    int parentRows = activityRepository.updateTimestampWhereMatch(riaKey, activityUpdateTimestamp);
    if (parentRows == 0) {
      throw new EditConflictException(RESELECT_MESSAGE);
    }
    SparLog.info("Updated activity {} update timestamp", riaKey);

    int detachRows = testResultRepository.detachTestFromTray(riaKey);
    if (detachRows == 0) {
      throw new EditConflictException(RESELECT_MESSAGE);
    }
    SparLog.info("Detached test {} from tray {}", riaKey, germinatorTrayId);
  }

  /**
   * Retrieve the contents of a germinator tray.
   *
   * @param germinatorTrayId the ID of the germinator tray
   * @return the tray contents, or an empty list if the tray exists but has no contents
   * @throws ResponseStatusException if the tray ID is null or the tray does not exist
   */
  public List<GerminatorTrayContentsDto> getTrayContents(Integer germinatorTrayId) {
    if (germinatorTrayId == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Germinator tray ID cannot be null");
    }

    if (!germinatorTrayRepository.existsById(germinatorTrayId)) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "Germinator tray not found with ID: " + germinatorTrayId);
    }

    return germinationTrayContentsRepository.findByGerminatorTrayId(germinatorTrayId).stream()
        .map(this::toDto)
        .toList();
  }

  private GerminatorTrayContentsDto toDto(Object[] row) {
    var entity = (GerminationTrayContentsEntity) row[0];
    var updateTimestamp = (LocalDateTime) row[1];
    return new GerminatorTrayContentsDto(
        entity.getGerminatorTrayId(),
        entity.getRequestId(),
        entity.getVegetationSt(),
        entity.getSeedlotNumber(),
        entity.getSoakEndDate(),
        entity.getWarmStratStartDate(),
        entity.getDrybackStartDate(),
        entity.getGerminatorEntry(),
        entity.getStratStartDate(),
        entity.getTestCompleteInd(),
        entity.getAcceptResultInd(),
        entity.getGerminatorId(),
        entity.getRiaSkey(),
        updateTimestamp);
  }

  private String normalizeBlankToNull(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isBlank() ? null : trimmed;
  }

  /**
   * Search for germinator trays matching the given criteria. Every criterion is optional but at
   * least one is required. If {@code requestIdOrItem} is 12 characters, the last character is the
   * item ID; if 11, it is the request ID only. Date ranges need both ends with from &lt;= to and
   * cover whole days.
   *
   * @param request the search criteria DTO
   * @return matching trays ordered by tray ID, or an empty list
   * @throws ResponseStatusException 400 for an open search, a bad request ID/item length, or an
   *     incomplete / reversed date range
   */
  public List<GerminatorTraySearchResponseDto> searchGerminatorTrays(
      GerminatorTraySearchRequestDto request) {
    String seedlotOrFamilyLot = normalizeBlankToNull(request.seedlotOrFamilyLot());
    String requestIdOrItem = normalizeBlankToNull(request.requestIdOrItem());
    String species = normalizeBlankToNull(request.species());
    String requestType = normalizeBlankToNull(request.requestType());
    List<Integer> trayIds = cleanList(request.germinatorTrayIds());
    List<String> testTypes = cleanList(request.testTypes());
    List<String> activityIds = cleanList(request.activityIds());

    checkRange("actualStartDate", request.actualStartDateFrom(), request.actualStartDateTo());
    checkRange("germinatorEntry", request.germinatorEntryFrom(), request.germinatorEntryTo());
    checkRange("dryback", request.drybackFrom(), request.drybackTo());
    checkRange("stratStart", request.stratStartFrom(), request.stratStartTo());
    boolean hasStart = request.actualStartDateFrom() != null;
    boolean hasEntry = request.germinatorEntryFrom() != null;
    boolean hasDryback = request.drybackFrom() != null;
    boolean hasStrat = request.stratStartFrom() != null;

    SparLog.info("Searching germinator trays");

    // Prevent open search
    if (trayIds.isEmpty() && testTypes.isEmpty() && activityIds.isEmpty()
        && seedlotOrFamilyLot == null && requestIdOrItem == null && species == null
        && requestType == null && !hasStart && !hasEntry && !hasDryback && !hasStrat) {
      SparLog.info("Rejecting open search: no criteria");
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "At least one search criterion is required");
    }

    // Request ID / item split (same pattern as existing search logic)
    String requestId = null;
    String itemId = null;
    if (requestIdOrItem != null) {
      int lengthOfIdOrItem = requestIdOrItem.length();
      if (lengthOfIdOrItem != 11 && lengthOfIdOrItem != 12) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "requestId or requestItem must be exactly 11 or 12 characters");
      }
      requestId = requestIdOrItem.substring(0, 11);
      if (lengthOfIdOrItem == 12) {
        itemId = requestIdOrItem.substring(11);
      }
    }

    boolean noActivityFilter = seedlotOrFamilyLot == null && requestId == null;
    boolean noContentsFilter = activityIds.isEmpty() && species == null && requestType == null
        && !hasEntry && !hasDryback && !hasStrat;

    List<GerminatorTraySearchResponseDto> results =
        germinatorTrayRepository.searchGerminatorTrays(
            trayIds.isEmpty(), trayIds.isEmpty() ? List.of(-1) : trayIds,
            testTypes.isEmpty(), testTypes.isEmpty() ? List.of("") : testTypes,
            activityIds.isEmpty(), activityIds.isEmpty() ? List.of("") : activityIds,
            noActivityFilter, seedlotOrFamilyLot, requestId, itemId,
            noContentsFilter, species, requestType,
            !hasStart, startOfDay(request.actualStartDateFrom()),
            startOfNextDay(request.actualStartDateTo()),
            !hasEntry, startOfDay(request.germinatorEntryFrom()),
            startOfNextDay(request.germinatorEntryTo()),
            !hasDryback, startOfDay(request.drybackFrom()),
            startOfNextDay(request.drybackTo()),
            !hasStrat, startOfDay(request.stratStartFrom()),
            startOfNextDay(request.stratStartTo()));

    SparLog.info("Tray search returned {} result(s)", results.size());

    return results;
  }

  private static <T> List<T> cleanList(List<T> values) {
    if (values == null) {
      return List.of();
    }
    return values.stream()
        .filter(v -> v != null && !(v instanceof String str && str.isBlank()))
        .map(v -> v instanceof String str ? (T) str.trim() : v)
        .toList();
  }

  private static void checkRange(String name, LocalDate from, LocalDate to) {
    if ((from == null) != (to == null)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, name + ": both From and To dates are required");
    }
    if (from != null && from.isAfter(to)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, name + ": From date must not be after To date");
    }
  }

  // Dummy value when absent: the query ignores it via its "none" flag.
  private static LocalDateTime startOfDay(LocalDate d) {
    return (d == null ? LocalDate.of(1900, 1, 1) : d).atStartOfDay();
  }

  private static LocalDateTime startOfNextDay(LocalDate d) {
    return (d == null ? LocalDate.of(1900, 1, 1) : d).plusDays(1).atStartOfDay();
  }
}
