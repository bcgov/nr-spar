package ca.bc.gov.oracleapi.service.consep;

import ca.bc.gov.oracleapi.config.SparLog;
import ca.bc.gov.oracleapi.dto.consep.ActivityCreateDto;
import ca.bc.gov.oracleapi.dto.consep.ActivityFormDto;
import ca.bc.gov.oracleapi.dto.consep.ActivitySearchResponseDto;
import ca.bc.gov.oracleapi.dto.consep.AddGermTestValidationResponseDto;
import ca.bc.gov.oracleapi.dto.consep.CopyGerminationTestResultsDto;
import ca.bc.gov.oracleapi.dto.consep.GermCountSlotDto;
import ca.bc.gov.oracleapi.dto.consep.GerminationTestDuplicateValidationResponseDto;
import ca.bc.gov.oracleapi.dto.consep.RequestSeedlotValidationResponseDto;
import ca.bc.gov.oracleapi.dto.consep.StandardActivityDto;
import ca.bc.gov.oracleapi.entity.consep.ActivityEntity;
import ca.bc.gov.oracleapi.entity.consep.GermCountEntity;
import ca.bc.gov.oracleapi.entity.consep.StandardActivityEntity;
import ca.bc.gov.oracleapi.entity.consep.TestResultEntity;
import ca.bc.gov.oracleapi.entity.projection.RequestSeedlotProj;
import ca.bc.gov.oracleapi.exception.EditConflictException;
import ca.bc.gov.oracleapi.mapper.GermCountMapper;
import ca.bc.gov.oracleapi.repository.consep.ActivityRepository;
import ca.bc.gov.oracleapi.repository.consep.GermCountRepository;
import ca.bc.gov.oracleapi.repository.consep.SparRequestRepository;
import ca.bc.gov.oracleapi.repository.consep.StandardActivityRepository;
import ca.bc.gov.oracleapi.repository.consep.TestRegimeRepository;
import ca.bc.gov.oracleapi.repository.consep.TestResultRepository;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** The class for Activity Service. */
@Service
@RequiredArgsConstructor
public class ActivityService {

  private final ActivityRepository activityRepository;
  private final TestResultRepository testResultRepository;
  private final StandardActivityRepository standardActivityRepository;
  private final TestRegimeRepository testRegimeRepository;
  private final SparRequestRepository sparRequestRepository;
  private final GermCountRepository germCountRepository;
  private final GermCountMapper germCountMapper;

  /** What the legacy CNSL25 screen stamped as the updater of a copied germ count. */
  static final String COPY_UPDATE_USERID = "CONSEP CNSL25 Copy Data";

  private StandardActivityDto toStandardActivityDto(StandardActivityEntity a) {
    return new StandardActivityDto(
        a.getStandardActivityId(),
        a.getActivityDesc(),
        a.getActivityTypeCd(),
        a.getTestCategoryCd(),
        a.getSignificantStatusIndicator(),
        a.getActivityDuration(),
        a.getActivityTimeUnit());
  }

  /**
   * Refuses edits to a test that is completed or accepted (#2784): after that, dates,
   * category, comment and results are all read-only. Any non-zero indicator counts, since
   * SPAR writes 1 and legacy CONSEP wrote -1.
   *
   * <p>The flags are read under a row lock held until the caller commits, so this must run
   * inside the caller's write transaction.
   *
   * @throws ResponseStatusException 409, so the client reloads and shows the locked test
   */
  @Transactional(Transactional.TxType.MANDATORY)
  public void assertTestEditable(@NonNull BigDecimal riaKey) {
    testResultRepository.findByIdForUpdate(riaKey).ifPresent(test -> {
      if (isSet(test.getTestCompleteInd()) || isSet(test.getAcceptResult())) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "This test is completed and can no longer be edited");
      }
    });
  }

  private static boolean isSet(Integer indicator) {
    return indicator != null && indicator != 0;
  }

  /**
   * Update activity table with optimistic locking (issue #2516).
   *
   * @param riaKey the identifier key
   * @param activityFormDto an object with the values to be updated, including the
   *     updateTimestamp the client last read
   * @return the reloaded activity, carrying the new updateTimestamp
   * @throws ResponseStatusException 409 if the row changed since it was read, 404 if absent
   */
  @Transactional
  public ActivityEntity updateActivityField(
      @NonNull BigDecimal riaKey,
      @NonNull ActivityFormDto activityFormDto
  ) {
    SparLog.info("Updating activity with riaKey: {}", riaKey);

    int rows = activityRepository.updateActivityFieldWithLock(
        riaKey,
        activityFormDto.actualBeginDateTime(),
        activityFormDto.actualEndDateTime(),
        activityFormDto.testCategoryCode(),
        activityFormDto.riaComment(),
        activityFormDto.updateTimestamp());

    if (rows == 0) {
      throw activityLockFailure(riaKey);
    }

    SparLog.info("Activity with riaKey: {} updated successfully.", riaKey);
    return activityRepository.findById(riaKey).orElseThrow(
        () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Activity not found"));
  }

  /**
   * Optimistic lock for edits that change child rows of a test (replicates, debris) and so have no
   * timestamp of their own: stamps the activity's update timestamp only if it still matches the
   * one the caller read. Run it inside the caller's write transaction, before
   * {@link #assertTestEditable(BigDecimal)}, so activity and test-result locks are acquired in the
   * same order as germination-header and tray updates.
   *
   * @param riaKey the identifier key of the test
   * @param expectedUpdateTimestamp the activity updateTimestamp the client last read
   * @throws ResponseStatusException 404 if the activity is absent, 409
   *     ({@link EditConflictException}) if it changed since it was read
   */
  public void touchActivityOrConflict(
      @NonNull BigDecimal riaKey, LocalDateTime expectedUpdateTimestamp) {
    if (activityRepository.updateTimestampWhereMatch(riaKey, expectedUpdateTimestamp) == 0) {
      throw activityLockFailure(riaKey);
    }
  }

  /**
   * Touches an activity using its expected version and returns the timestamp written by the
   * database. Must run inside the caller's write transaction.
   */
  public LocalDateTime touchActivityAndGetTimestampOrConflict(
      @NonNull BigDecimal riaKey, LocalDateTime expectedUpdateTimestamp) {
    touchActivityOrConflict(riaKey, expectedUpdateTimestamp);
    return activityRepository.findUpdateTimestamp(riaKey).orElseThrow(
        () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Activity not found"));
  }

  /** A 404 if the activity is gone, otherwise the 409 carrying its current timestamp. */
  private ResponseStatusException activityLockFailure(BigDecimal riaKey) {
    Optional<LocalDateTime> current = activityRepository.findUpdateTimestamp(riaKey);
    if (current.isEmpty() && !activityRepository.existsById(riaKey)) {
      return new ResponseStatusException(HttpStatus.NOT_FOUND, "Activity not found");
    }
    SparLog.warn("Optimistic lock conflict on activity riaKey: {}", riaKey);
    return new EditConflictException(
        EditConflictException.DEFAULT_MESSAGE, current.orElse(null));
  }

  /**
   * This function validates Activity part of the data to be submitted for testing activities.
   * Throws exception if validation fails.
   *
   * @param activityData activity entity to be validated
   * @throws ResponseStatusException if any validation fails
   */
  public void validateActivityData(ActivityEntity activityData) {
    SparLog.info("Validating activity data");

    if (activityData.getTestCategoryCode() == null) {
      SparLog.error("Activity data validation failed: Test category code is missing");
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Test category code is missing");
    }

    if (activityData.getActualBeginDateTime() == null
        || activityData.getActualBeginDateTime().compareTo(LocalDateTime.now()) > 0) {
      SparLog.error("Activity data validation failed: "
          + "Actual begin date time is missing or in the future");
      throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST,
        "Actual begin date time is missing or in the future");
    }

    if (activityData.getActualEndDateTime() == null
        || activityData.getActualEndDateTime().compareTo(LocalDateTime.now()) > 0) {
      SparLog.error("Activity data validation failed: "
          + "Actual end date time is missing or in the future");
      throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST,
        "Actual end date time is missing or in the future");
    }
  }

  /**
   * Creates a new ActivityEntity from ActivityCreateDto and saves it to the database.
   *
   * @param activityCreateDto The DTO containing activity data to be created.
   * @return The saved ActivityEntity.
   */
  @Transactional
  public ActivitySearchResponseDto createActivity(ActivityCreateDto activityCreateDto) {
    SparLog.info("Create a new activity");

    if (activityCreateDto.plannedStartDate().isAfter(activityCreateDto.plannedEndDate())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Planned start date must be before planned end date."
      );
    }

    boolean hasSeedlot = activityCreateDto.seedlotNumber() != null
        && !activityCreateDto.seedlotNumber().isBlank();
    boolean hasFamilyLot = activityCreateDto.familyLotNumber() != null
        && !activityCreateDto.familyLotNumber().isBlank();
    if (hasSeedlot == hasFamilyLot) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Exactly one of seedlotNumber or familyLotNumber must be provided"
          + " (provide one, but not both or neither)."
      );
    }

    String standardActivityId = activityCreateDto.standardActivityId();
    String testCategoryCd = activityCreateDto.testCategoryCd();
    StandardActivityEntity standardActivity = standardActivityRepository
        .findById(standardActivityId)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "StandardActivityId '" + standardActivityId + "' does not exist."
        ));
    boolean isTestActivity = standardActivity.getTestCategoryCd() != null;
    if (isTestActivity) {
      if (testCategoryCd == null || testCategoryCd.isBlank()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Test category code is required for the selected test activity."
        );
      }
    } else {
      if (testCategoryCd != null && !testCategoryCd.isBlank()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "The selected activity is not a test activity; test category code should be null."
        );
      }
    }

    BigDecimal requestSkey = activityCreateDto.requestSkey();
    if (isTestActivity && requestSkey != null) {
      if (!"STD".equals(testCategoryCd)) {
        String requestTypeSt = sparRequestRepository.findRequestTypeStByRequestSkey(requestSkey);
        if ("SRQ".equals(requestTypeSt)) { // Seedling request
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "TEST_CATEGORY_CD must be 'STD' because Request ID is a Seedling Request"
          );
        }
      }
    }

    Integer processResultIndicator;
    Integer testResultIndicator;
    if (testCategoryCd == null) {
      processResultIndicator = -1;
      testResultIndicator = 0;
    } else {
      processResultIndicator = 0;
      testResultIndicator = -1;
    }

    ActivityEntity newActivityEntity = new ActivityEntity();

    // Map fields from dto to entity
    newActivityEntity.setStandardActivityId(activityCreateDto.standardActivityId());
    newActivityEntity.setActivityTypeCode(activityCreateDto.activityTypeCd());
    newActivityEntity.setTestCategoryCode(activityCreateDto.testCategoryCd());
    newActivityEntity.setPlannedStartDate(activityCreateDto.plannedStartDate());
    newActivityEntity.setPlannedEndDate(activityCreateDto.plannedEndDate());
    newActivityEntity.setRevisedStartDate(activityCreateDto.revisedStartDate());
    newActivityEntity.setRevisedEndDate(activityCreateDto.revisedEndDate());
    newActivityEntity.setActivityDuration(activityCreateDto.activityDuration());
    newActivityEntity.setActivityTimeUnit(activityCreateDto.activityTimeUnit());
    newActivityEntity.setSignificantStatusIndicator(activityCreateDto.significantStatusIndicator());
    newActivityEntity.setProcessCommitIndicator(activityCreateDto.processCommitIndicator());
    newActivityEntity.setProcessResultIndicator(processResultIndicator);
    newActivityEntity.setTestResultIndicator(testResultIndicator);
    newActivityEntity.setRequestSkey(activityCreateDto.requestSkey());
    newActivityEntity.setRequestId(activityCreateDto.requestId());
    newActivityEntity.setItemId(activityCreateDto.itemId());
    newActivityEntity.setVegetationState(activityCreateDto.vegetationState());
    newActivityEntity.setSeedlotNumber(activityCreateDto.seedlotNumber());
    newActivityEntity.setFamilyLotNumber(activityCreateDto.familyLotNumber());
    newActivityEntity.setUpdateTimestamp(LocalDateTime.now());

    ActivityEntity savedActivityEntity = activityRepository.save(newActivityEntity);
    SparLog.info("Activity with riaKey: {} saved successfully.", savedActivityEntity.getRiaKey());

    // If processCommitIndicator == -1, clear that flag for others in the same request/item
    if (activityCreateDto.processCommitIndicator() != null
        && activityCreateDto.processCommitIndicator() == -1
    ) {
      activityRepository.clearExistingProcessCommitment(
          savedActivityEntity.getRequestSkey(),
          savedActivityEntity.getItemId(),
          savedActivityEntity.getRiaKey()
      );
      SparLog.info("Process commitment of activity with riaKey: {} were updated successfully.",
          savedActivityEntity.getRiaKey());
    }

    // If adding a test type activity
    if (isTestActivity) {
      TestResultEntity testResult = new TestResultEntity();
      testResult.setRiaKey(savedActivityEntity.getRiaKey());
      testResult.setActivityType(savedActivityEntity.getActivityTypeCode());
      testResult.setTestCategory(savedActivityEntity.getTestCategoryCode());
      testResult.setUpdateTimestamp(LocalDateTime.now());
      testResultRepository.save(testResult);
    }

    List<String> germTestCodes =
        testRegimeRepository.findAllGermTestActivityTypeCodes();
    boolean isGermTest = germTestCodes.contains(activityCreateDto.activityTypeCd());

    return mapActivityEntityToSearchResponseDto(savedActivityEntity, isGermTest);
  }

  /**
   * Retrieves all unique standard activity IDs and descriptions used for seedlot and/or family lot
   * contexts.
   *
   * @param isFamilyLot true for familylot
   * @param isSeedlot true for seedlot
   * @return list of StandardActivityDto
   */
  public List<StandardActivityDto> getStandardActivityIds(boolean isFamilyLot, boolean isSeedlot) {
    List<StandardActivityEntity> activities = new ArrayList<>();
    if (isFamilyLot) {
      activities.addAll(standardActivityRepository.findAllFamilyLotActivities());
    }
    if (isSeedlot) {
      activities.addAll(standardActivityRepository.findAll());
    }
    // If neither, return empty
    if (!isFamilyLot && !isSeedlot) {
      return List.of();
    }

    // Remove duplicates by id
    Map<String, StandardActivityEntity> map = new HashMap<>();
    for (StandardActivityEntity a : activities) {
      map.putIfAbsent(a.getStandardActivityId(), a);
    }
    return map.values().stream()
        .sorted(
            Comparator.comparing(
                StandardActivityEntity::getActivityDesc,
                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
        .map(this::toStandardActivityDto)
        .toList();
  }

  /**
   * Validates whether the given activity type code represents a germ test
   * and whether it matches the current accepted A-rank germ test for the specified seedlot or family lot.
   *
   * @param activityTypeCode the activity type code to validate
   * @param seedlotNumber the seedlot number to check against
   * @param familyLotNumber the family lot number to check against
   * @return an AddGermTestValidationResponseDto containing:
   *         - {@code germTest}: whether the activity type is a germ test
   *         - {@code matchesCurrentTypeCode}: whether it matches the current A-rank germ test
   *         - {@code currentTypeCode}: the current accepted A-rank type code if it does not match, {@code null} otherwise
   * @throws ResponseStatusException with {@code HttpStatus.CONFLICT} if multiple accepted A-rank germ tests exist
   */
  public AddGermTestValidationResponseDto validateAddGermTest(
      String activityTypeCode,
      String seedlotNumber,
      String familyLotNumber
  ) {
    boolean hasSeedlot = seedlotNumber != null && !seedlotNumber.isBlank();
    boolean hasFamilyLot = familyLotNumber != null && !familyLotNumber.isBlank();
    if (hasSeedlot == hasFamilyLot) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Exactly one of seedlotNumber or familyLotNumber must be provided"
      );
    }

    List<String> germTestCodes =
        testRegimeRepository.findAllGermTestActivityTypeCodes();
    boolean isGermTest = germTestCodes.contains(activityTypeCode);
    if (!isGermTest) {
      return new AddGermTestValidationResponseDto(
          false,
          true,
          null
      );
    }

    // Find current accepted A-rank germ test for the seedlot/family lot
    List<String> currentAcceptedCodes =
        activityRepository.findTypeCodeForAcceptedGermTestRankA(
            seedlotNumber,
            familyLotNumber
        );
    if (currentAcceptedCodes.size() > 1) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "Multiple accepted A-rank germ tests exist for this seedlot/family lot"
      );
    }
    if (currentAcceptedCodes.isEmpty()) {
      return new AddGermTestValidationResponseDto(
          true,
          true,
          null
      );
    }
    String currentTypeCode = currentAcceptedCodes.get(0);
    boolean matches = activityTypeCode.equals(currentTypeCode);
    return new AddGermTestValidationResponseDto(
        true,
        matches,
        currentTypeCode
    );
  }

  /**
   * Maps an {@link ActivityEntity} to an {@link ActivitySearchResponseDto} for use
   * in activity search results and table displays.
   *
   * @param e the persisted {@link ActivityEntity} to map
   * @param isGermTest whether the activity represents a germination test
   * @return a populated {@link ActivitySearchResponseDto} suitable for search result displays
   */
  public static ActivitySearchResponseDto mapActivityEntityToSearchResponseDto(
      ActivityEntity e,
      boolean isGermTest
  ) {
    return new ActivitySearchResponseDto(
        e.getSeedlotNumber() != null ? e.getSeedlotNumber() : e.getFamilyLotNumber(),
        e.getRequestId() + "-" + e.getItemId(),
        e.getVegetationState(),
        e.getStandardActivityId(),
        null,
        null,
        e.getTestCategoryCode(),
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        e.getSignificantStatusIndicator(),
        null,
        e.getRevisedEndDate() != null ? e.getRevisedEndDate().atStartOfDay() : null,
        null,
        null,
        null,
        e.getRequestSkey() != null ? e.getRequestSkey().intValue() : null,
        e.getRequestId(),
        e.getItemId(),
        null,
        e.getRiaKey().intValue(),
        e.getActivityTypeCode(),
        isGermTest ? -1 : 0,
        null,
        e.getUpdateTimestamp()
    );
  }

  /**
   * Retrieves all standard activities that correspond to a germination test type, ordered by
   * activity description for display in a dropdown.
   *
   * @return list of StandardActivityDto
   */
  public List<StandardActivityDto> getGerminationTestTypes() {
    return standardActivityRepository.findGerminationTestActivities().stream()
        .map(this::toStandardActivityDto)
        .toList();
  }

  /**
   * Validates whether a copied germination test would create a duplicate based on an exact match of
   * seedlot number, standard activity ID, actual begin datetime, and actual end datetime.
   *
   * <p>This method is used for copy-result validation before inserting a new germination test. The
   * validation succeeds only when no existing record matches all four values exactly.
   *
   * @param seedlotNumber the seedlot number to check
   * @param standardActivityId the standard activity identifier for the germination test
   * @param actualBeginDateTime the actual test start timestamp
   * @param actualEndDateTime the actual test end timestamp
   * @return a validation result where {@code valid} is {@code false} when a duplicate already
   *     exists, and {@code true} when no matching record is found
   */
  public GerminationTestDuplicateValidationResponseDto validateDuplicateGerminationTest(
      String seedlotNumber,
      String standardActivityId,
      LocalDateTime actualBeginDateTime,
      LocalDateTime actualEndDateTime) {

    if (seedlotNumber == null
        || seedlotNumber.isBlank()
        || standardActivityId == null
        || standardActivityId.isBlank()
        || actualBeginDateTime == null
        || actualEndDateTime == null) {
      return new GerminationTestDuplicateValidationResponseDto(
          false,
          "Seedlot number, standard activity ID, and actual begin/end timestamps are required.");
    }

    boolean duplicateExists =
        activityRepository.existsDuplicateGerminationTest(
            seedlotNumber, standardActivityId, actualBeginDateTime, actualEndDateTime);

    if (duplicateExists) {
      return new GerminationTestDuplicateValidationResponseDto(
          false,
          "A germination test already exists for this seedlot number, standard activity ID,"
              + " and begin/end datetime.");
    }

    return new GerminationTestDuplicateValidationResponseDto(true, "");
  }

  /**
   * Resolves a seedlot number and request ID to the request-seedlot row they identify, for the
   * Copy Results screen, and checks that the seedlot is the same species as the one in context.
   *
   * <p>A resolved row is returned whether or not the pair is usable, so a caller that rejects it
   * on species can show which species it actually found.
   *
   * @param seedlotNumber the seedlot being copied to
   * @param requestId the request item (aka request ID) being copied to
   * @param fromVegetationSt species of the seedlot in context, which the target must match
   * @return the validation result, carrying the resolved row when one was found
   */
  public RequestSeedlotValidationResponseDto validateRequestSeedlot(
      String seedlotNumber, String requestId, String fromVegetationSt) {

    if (seedlotNumber == null || seedlotNumber.isBlank()
        || requestId == null || requestId.isBlank()
        || fromVegetationSt == null || fromVegetationSt.isBlank()) {
      return RequestSeedlotValidationResponseDto.invalid(
          "Seedlot number, request ID, and the seedlot in context are required.");
    }

    Optional<RequestSeedlotProj> found =
        sparRequestRepository.findBySeedlotNumberAndRequestId(seedlotNumber, requestId);

    if (found.isEmpty()) {
      return RequestSeedlotValidationResponseDto.invalid(
          "No request item found for this seedlot number and request ID.");
    }

    RequestSeedlotProj row = found.get();
    boolean sameSpecies = fromVegetationSt.equals(row.getVegetationSt());

    return new RequestSeedlotValidationResponseDto(
        sameSpecies,
        sameSpecies ? "" : "To Seedlot must be the same species as the seedlot in context.",
        row.getRequestItem(),
        row.getRequestSkey(),
        row.getItemId(),
        row.getSeedlotNumber(),
        row.getVegetationSt());
  }

  /**
   * Copies a germination test's results to a new germination test for another seedlot/request,
   * for the Copy Results screen.
   *
   * <p>Both checks the screen runs are repeated here: the target must be a request-seedlot row of
   * the same species, and must not already have this test with the same actual begin/end.
   *
   * <p>The copy is a new, standard, not-yet-accepted test: category {@code STD}, every result
   * indicator cleared. Each daily count that carries a {@code DAILY_GERM_SKEY} gets a fresh key:
   * sharing the source's keys would let an edit or delete of one test's abnormals land on the
   * other. Abnormals themselves are not copied -- the business no longer uses them.
   *
   * @param sourceRiaKey the germination test being copied
   * @param target the seedlot and request being copied to
   * @return the new activity
   * @throws ResponseStatusException 404 if the source test is absent, 400 if it cannot be copied
   *     or the target is not a usable request seedlot, 409 if the target already has the test
   */
  @Transactional
  public ActivitySearchResponseDto copyGerminationTestResults(
      BigDecimal sourceRiaKey, CopyGerminationTestResultsDto target) {
    // Locking the source serializes concurrent copies of this test: the second waits for the
    // first to commit, then its duplicate check sees the first copy and returns 409.
    // ponytail: copies of *different* source tests that happen to share the same standard
    // activity and begin/end onto one target are not serialized; a unique constraint on the
    // CONSEP table would be needed for that.
    ActivityEntity source = activityRepository.findByIdForUpdate(sourceRiaKey)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "No activity found for RIA_SKEY: " + sourceRiaKey));
    TestResultEntity sourceResult = testResultRepository.findById(sourceRiaKey)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "No test result found for RIA_SKEY: " + sourceRiaKey));

    if (!testRegimeRepository.findAllGermTestActivityTypeCodes()
        .contains(source.getActivityTypeCode())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Only germination test results can be copied.");
    }
    if (source.getSeedlotNumber() == null || source.getSeedlotNumber().isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Only a seedlot's test results can be copied.");
    }
    if (source.getActualBeginDateTime() == null || source.getActualEndDateTime() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "The test being copied has no actual begin and end dates.");
    }
    // Checked here too: validateDuplicateGerminationTest reports a missing ID as invalid,
    // which the caller below would otherwise turn into a 409 "already exists".
    if (source.getStandardActivityId() == null || source.getStandardActivityId().isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "The test being copied has no standard activity.");
    }

    RequestSeedlotValidationResponseDto pair = validateRequestSeedlot(
        target.seedlotNumber(), target.requestId(), source.getVegetationState());
    if (!pair.valid()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, pair.message());
    }
    GerminationTestDuplicateValidationResponseDto duplicate = validateDuplicateGerminationTest(
        pair.seedlotNumber(), source.getStandardActivityId(),
        source.getActualBeginDateTime(), source.getActualEndDateTime());
    if (!duplicate.valid()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, duplicate.message());
    }

    LocalDateTime now = LocalDateTime.now();
    String requestItem = pair.requestItem();

    ActivityEntity copy = new ActivityEntity();
    copy.setRequestSkey(pair.requestSkey());
    copy.setItemId(pair.itemId());
    copy.setRequestId(requestItem.substring(0, Math.min(11, requestItem.length())));
    copy.setSeedlotNumber(pair.seedlotNumber());
    copy.setVegetationState(pair.vegetationSt());
    copy.setActivityTypeCode(source.getActivityTypeCode());
    copy.setStandardActivityId(source.getStandardActivityId());
    copy.setTestCategoryCode("STD");
    copy.setSignificantStatusIndicator(0);
    copy.setActivityDuration(source.getActivityDuration());
    copy.setActivityTimeUnit(source.getActivityTimeUnit());
    copy.setProcessCommitIndicator(0);
    copy.setProcessResultIndicator(0);
    copy.setTestResultIndicator(-1);
    copy.setActualBeginDateTime(source.getActualBeginDateTime());
    copy.setActualEndDateTime(source.getActualEndDateTime());
    copy.setUpdateTimestamp(now);
    copy.setRiaComment("Test results copied from Seedlot " + source.getSeedlotNumber());
    ActivityEntity saved = activityRepository.save(copy);
    BigDecimal copyRiaKey = saved.getRiaKey();

    TestResultEntity result = new TestResultEntity();
    result.setRiaKey(copyRiaKey);
    result.setTestCategory("STD");
    result.setStandardTest(-1);
    result.setAcceptResult(0);
    result.setTestCompleteInd(0);
    result.setOriginalTest(0);
    result.setCurrentTest(0);
    result.setActivityType(sourceResult.getActivityType());
    result.setGerminationPct(sourceResult.getGerminationPct());
    result.setGerminationValue(sourceResult.getGerminationValue());
    result.setPeakValueGrmPct(sourceResult.getPeakValueGrmPct());
    result.setPeakValueNoDays(sourceResult.getPeakValueNoDays());
    result.setMoisturePct(BigDecimal.ZERO);
    result.setWeightPer100(BigDecimal.ZERO);
    result.setSeedsPerGram(0);
    result.setPurityPct(BigDecimal.ZERO);
    result.setOtherTestResult(BigDecimal.ZERO);
    result.setReSampleInd(0);
    result.setUpdateTimestamp(now);
    testResultRepository.save(result);

    germCountRepository.findById(sourceRiaKey)
        .ifPresent(counts -> copyGermCounts(counts, copyRiaKey, now));

    SparLog.info("Copied germination test {} to {}", sourceRiaKey, copyRiaKey);
    return mapActivityEntityToSearchResponseDto(saved, true);
  }

  private void copyGermCounts(GermCountEntity source, BigDecimal riaKey, LocalDateTime now) {
    GermCountEntity copy = new GermCountEntity();
    BeanUtils.copyProperties(source, copy);
    List<GermCountSlotDto> slots = germCountMapper.buildSlots(source).stream()
        .filter(s -> s.dailyGermSkey() != null)
        .map(s -> new GermCountSlotDto(
            s.slotIndex(), germCountRepository.nextDailyGermSkey(), s.countDt(), s.dayNoOfTest(),
            s.rep1NoSeedsGerm(), s.rep2NoSeedsGerm(), s.rep3NoSeedsGerm(), s.rep4NoSeedsGerm(),
            s.cumulativeGerm()))
        .toList();
    germCountMapper.applySlots(slots, copy);
    copy.setRiaSkey(riaKey);
    copy.setUpdateUserid(COPY_UPDATE_USERID);
    copy.setUpdateTimestamp(now);
    germCountRepository.save(copy);
  }
}
