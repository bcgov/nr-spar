package ca.bc.gov.oracleapi.service.consep;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import ca.bc.gov.oracleapi.dto.consep.PurityDebrisDto;
import ca.bc.gov.oracleapi.dto.consep.PurityDebrisFormDto;
import ca.bc.gov.oracleapi.dto.consep.PurityReplicateDto;
import ca.bc.gov.oracleapi.dto.consep.ActivityFormDto;
import ca.bc.gov.oracleapi.dto.consep.PurityAutosaveFormDto;
import ca.bc.gov.oracleapi.dto.consep.PurityReplicateFormDto;
import ca.bc.gov.oracleapi.dto.consep.PurityTestDto;
import ca.bc.gov.oracleapi.entity.consep.ActivityEntity;
import ca.bc.gov.oracleapi.entity.consep.PurityDebrisEntity;
import ca.bc.gov.oracleapi.entity.consep.PurityReplicateEntity;
import ca.bc.gov.oracleapi.entity.consep.TestResultEntity;
import ca.bc.gov.oracleapi.entity.consep.idclass.DebrisId;
import ca.bc.gov.oracleapi.entity.consep.idclass.ReplicateId;
import ca.bc.gov.oracleapi.exception.InvalidTestActivityKeyException;
import ca.bc.gov.oracleapi.repository.consep.ActivityRepository;
import ca.bc.gov.oracleapi.repository.consep.PurityDebrisRepository;
import ca.bc.gov.oracleapi.repository.consep.PurityReplicateRepository;
import ca.bc.gov.oracleapi.repository.consep.TestResultRepository;
import ca.bc.gov.oracleapi.response.ActivityMutationResult;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * The test class for purity test service.
 */
@ExtendWith(MockitoExtension.class)
class PurityTestServiceTest {

  private static final LocalDateTime UPDATE_TS = LocalDateTime.of(2024, 5, 1, 10, 15, 30);

  @Mock
  private ActivityRepository activityRepository;

  @Mock
  private TestResultRepository testResultRepository;

  @Mock
  private PurityReplicateRepository replicateRepository;

  @Mock
  private ActivityService activityService;

  @Mock
  private PurityDebrisRepository debrisRepository;

  @Autowired
  @InjectMocks
  private PurityTestService purityTestService;

  private BigDecimal riaKey;
  private ActivityEntity activityEntity;
  private TestResultEntity testResultEntity;
  private Integer replicateNumber = 1;
  private Integer debrisRank = 2;

  @BeforeEach
  void setUp() {
    riaKey = new BigDecimal("123");
    lenient().when(activityService.touchActivityAndGetTimestampOrConflict(any(), any()))
        .thenReturn(UPDATE_TS.plusNanos(123456000));

    activityEntity = new ActivityEntity();
    activityEntity.setTestCategoryCode("TEST");
    activityEntity.setActualBeginDateTime(LocalDateTime.now().plusDays(1));
    activityEntity.setActualEndDateTime(LocalDateTime.now().plusDays(2));
    activityEntity.setRiaComment("Test comment");

    testResultEntity = new TestResultEntity();
    testResultEntity.setTestCompleteInd(1);
    testResultEntity.setSampleDesc("Sample");
    testResultEntity.setMoistureStatus("Status");
    testResultEntity.setMoisturePct(new BigDecimal("50.5"));
    testResultEntity.setAcceptResult(1);
  }

  @Test
  @DisplayName("Get purity test content should succeed")
  void getPurityContent_shouldSucceed() {
    BigDecimal riaKey = new BigDecimal(1234567890);
    ReplicateId replicateId = new ReplicateId(riaKey, 1);

    PurityReplicateEntity replicate1 = new PurityReplicateEntity();
    replicate1.setId(replicateId);
    replicate1.setPureSeedWeight(new BigDecimal(12.345));
    replicate1.setOtherSeedWeight(new BigDecimal(45.678));
    replicate1.setInertMttrWeight(new BigDecimal(58.901));
    replicate1.setReplicateAccInd(1);
    replicate1.setOverrideReason("Replicate was re-tested due to abnormal moisture content.");

    List<PurityReplicateEntity> replicatesList = List.of(replicate1);
    List<Integer> replicateIds = IntStream.rangeClosed(1, 8)
            .boxed()
            .collect(Collectors.toList());

    when(replicateRepository.findByRiaKeyAndReplicateNumbers(riaKey, replicateIds))
            .thenReturn(replicatesList);

    LocalDateTime now = LocalDateTime.now();

    ActivityEntity activityData = new ActivityEntity();
    activityData.setRequestId("ABC123456");
    activityData.setSeedlotNumber("60000");
    activityData.setActivityTypeCode("MC");
    activityData.setTestCategoryCode("CNN");
    activityData.setRiaComment("Activity finished.");
    activityData.setActualEndDateTime(now.plusDays(30L));
    activityData.setActualBeginDateTime(now.minusDays(1L));

    when(activityRepository.findById(riaKey))
            .thenReturn(Optional.of(activityData));

    TestResultEntity testData = new TestResultEntity();
    testData.setTestCompleteInd(1);
    testData.setSampleDesc("Sample description.");
    testData.setMoistureStatus("MOI");
    testData.setMoisturePct(new BigDecimal(12.345));
    testData.setAcceptResult(1);

    when(testResultRepository.findById(riaKey))
            .thenReturn(Optional.of(testData));

    Optional<PurityTestDto> purityData = purityTestService
            .getPurityTestData(riaKey);

    assertEquals(purityData.get().testCompleteInd(), testData.getTestCompleteInd());
    assertEquals(purityData.get().sampleDesc(), testData.getSampleDesc());
    assertEquals(purityData.get().moistureStatus(), testData.getMoistureStatus());
    assertEquals(purityData.get().moisturePct(), testData.getMoisturePct());
    assertEquals(purityData.get().acceptResult(), testData.getAcceptResult());
    assertEquals(purityData.get().requestId(), activityData.getRequestId());
    assertEquals(purityData.get().seedlotNumber(), activityData.getSeedlotNumber());
    assertEquals(purityData.get().activityType(), activityData.getActivityTypeCode());
    assertEquals(purityData.get().testCategoryCode(), activityData.getTestCategoryCode());
    assertEquals(purityData.get().riaComment(), activityData.getRiaComment());
    assertEquals(purityData.get().actualBeginDateTime(), activityData.getActualBeginDateTime());
    assertEquals(purityData.get().actualEndDateTime(), activityData.getActualEndDateTime());
    purityData.get().replicatesList().forEach(
        rep -> {
            assertEquals(rep.riaKey(), replicate1.getId().getRiaKey());
            assertEquals(rep.replicateNumber(), replicate1.getId().getReplicateNumber());
            assertEquals(rep.pureSeedWeight(), replicate1.getPureSeedWeight());
            assertEquals(rep.otherSeedWeight(), replicate1.getOtherSeedWeight());
            assertEquals(rep.inertMttrWeight(), replicate1.getInertMttrWeight());
            assertEquals(rep.replicateAccInd(), replicate1.getReplicateAccInd());
            assertEquals(rep.overrideReason(), replicate1.getOverrideReason());
        }
    );
  }

  @Test
  @DisplayName("getPurityTest_errorTest")
  void getPurityTest_errorTest() {
    Assertions.assertThrows(ResponseStatusException.class,
        () -> {
          purityTestService.getPurityTestData(any());
        });
  }

  @Test
  @DisplayName("updateReplicateField - should return updated replicates")
  void updateReplicateField_shouldReturnUpdatedReplicates() {
    BigDecimal riaKey = new BigDecimal("1234567890");

    final PurityReplicateFormDto formDto = new PurityReplicateFormDto(
        1,
        new BigDecimal("1.0"),
        new BigDecimal("2.0"),
        new BigDecimal("3.0"),
        1,
        "override reason"
    );

    PurityReplicateEntity entity = new PurityReplicateEntity();
    ReplicateId replicateId = new ReplicateId(riaKey, 1);
    entity.setId(replicateId);
    entity.setPureSeedWeight(new BigDecimal("1.0"));
    entity.setOtherSeedWeight(new BigDecimal("2.0"));
    entity.setInertMttrWeight(new BigDecimal("3.0"));
    entity.setReplicateAccInd(1);
    entity.setOverrideReason("override reason");

    final List<PurityReplicateFormDto> requestList = List.of(formDto);

    List<PurityReplicateEntity> existingReplicates = List.of(entity);
    List<PurityReplicateEntity> savedReplicates = List.of(entity);

    when(replicateRepository.findByRiaKeyAndReplicateNumbers(riaKey, List.of(1)))
        .thenReturn(existingReplicates);
    when(replicateRepository.saveAll(anyList()))
        .thenReturn(savedReplicates);

    List<PurityReplicateEntity> result = purityTestService.updateReplicateField(
        riaKey, requestList);

    assertEquals(1, result.size());
    assertEquals(new BigDecimal("3.0"), result.get(0).getInertMttrWeight());

    verify(replicateRepository).findByRiaKeyAndReplicateNumbers(riaKey, List.of(1));
    verify(replicateRepository).saveAll(anyList());
  }

  @Test
  @DisplayName("Update existing debris")
  void updateDebris_shouldUpdateExisting() {
    DebrisId oldId = new DebrisId(riaKey, replicateNumber, debrisRank);
    PurityDebrisEntity existing = new PurityDebrisEntity();
    existing.setId(oldId);
    existing.setDebrisTypeCode("OLD");

    when(debrisRepository.findByIdRiaKeyAndIdReplicateNumberAndIdDebrisRank(
        riaKey, replicateNumber, debrisRank))
        .thenReturn(Optional.of(existing));

    when(debrisRepository.saveAll(anyList()))
        .thenAnswer(invocation -> invocation.getArgument(0));

    when(debrisRepository.findByRiaKeyAndReplicateNumbers(eq(riaKey), anyList()))
        .thenReturn(List.of(existing));
    PurityDebrisFormDto formDto = new PurityDebrisFormDto(
        replicateNumber, debrisRank, "NEW"
    );

    ActivityMutationResult<List<PurityDebrisDto>> mutation =
        purityTestService.updateDebris(riaKey, List.of(formDto), UPDATE_TS);
    List<PurityDebrisDto> result = mutation.body();

    assertEquals(1, result.size());
    assertEquals(UPDATE_TS.plusNanos(123456000), mutation.updateTimestamp());
    assertEquals("NEW", result.get(0).debrisTypeCode());
    assertEquals(debrisRank, result.get(0).debrisRank());
    assertEquals(riaKey, result.get(0).riaKey());
  }

  @Test
  @DisplayName("Create new debris if not found")
  void updateDebris_shouldCreateIfNotFound() {
    PurityDebrisFormDto formDto = new PurityDebrisFormDto(
        replicateNumber, debrisRank, "ABC"
    );

    DebrisId id = new DebrisId(riaKey, replicateNumber, debrisRank);
    PurityDebrisEntity entity = new PurityDebrisEntity();
    entity.setId(id);
    entity.setDebrisTypeCode("ABC");

  
    when(debrisRepository.findByIdRiaKeyAndIdReplicateNumberAndIdDebrisRank(
        riaKey, replicateNumber, debrisRank))
        .thenReturn(Optional.empty());
  
    when(debrisRepository.saveAll(anyList()))
        .thenAnswer(invocation -> invocation.getArgument(0));
    
    when(debrisRepository.findByRiaKeyAndReplicateNumbers(eq(riaKey), anyList()))
        .thenReturn(List.of(entity));
  
    List<PurityDebrisDto> result =
        purityTestService.updateDebris(riaKey, List.of(formDto), UPDATE_TS).body();
  
    assertEquals(1, result.size());
    assertEquals("ABC", result.get(0).debrisTypeCode());
    assertEquals(riaKey, result.get(0).riaKey());
    assertEquals(replicateNumber, result.get(0).replicateNumber());
  }

  @Test
  void validatePurityTestData_validData() {
    PurityReplicateDto replicateDto = new PurityReplicateDto(
        riaKey,
        1,
        new BigDecimal("12.345"),
        new BigDecimal("45.678"),
        new BigDecimal("58.901"),
        1,
        "Reason"
    );

    List<PurityReplicateDto> replicates = List.of(replicateDto);

    assertDoesNotThrow(() -> purityTestService.validatePurityReplicateData(replicates));
  }

  @Test
  void validatePurityData_missingRiaKey() {
    PurityReplicateDto replicateDto = new PurityReplicateDto(
        null,
        1,
        new BigDecimal("12.345"),
        new BigDecimal("45.678"),
        new BigDecimal("58.901"),
        1,
        "Reason"
    );
    List<PurityReplicateDto> replicates = List.of(replicateDto);

    assertThrows(ResponseStatusException.class, () ->
        purityTestService.validatePurityReplicateData(replicates));
  }

  @Test
  void validatePurityData_invalidPureSeedWeight() {
    PurityReplicateDto replicateDto = new PurityReplicateDto(
        riaKey,
        1,
        new BigDecimal("1000"),
        new BigDecimal("45.678"),
        new BigDecimal("58.901"),
        1,
        "Reason"
    );
    List<PurityReplicateDto> replicates = List.of(replicateDto);

    assertThrows(ResponseStatusException.class, () ->
        purityTestService.validatePurityReplicateData(replicates));
  }

  @Test
  void validatePurityData_invalidOtherSeedWeight() {
    PurityReplicateDto replicateDto = new PurityReplicateDto(
        riaKey,
        1,
        new BigDecimal("45.678"),
        new BigDecimal("1000"),
        new BigDecimal("58.901"),
        1,
        "Reason"
    );
    List<PurityReplicateDto> replicates = List.of(replicateDto);

    assertThrows(ResponseStatusException.class, () ->
        purityTestService.validatePurityReplicateData(replicates));
  }

  @Test
  void validatePurityData_invalidInertMttrWeight() {
    PurityReplicateDto replicateDto = new PurityReplicateDto(
        riaKey,
        1,
        new BigDecimal("45.678"),
        new BigDecimal("58.901"),
        new BigDecimal("1000"),
        1,
        "Reason"
    );
    List<PurityReplicateDto> replicates = List.of(replicateDto);

    assertThrows(ResponseStatusException.class, () ->
        purityTestService.validatePurityReplicateData(replicates));
  }

  @Test
  @DisplayName("Delete a single replicate should succeed")
  void deletePurityReplicate_shouldSucceed() {
    BigDecimal riaKey = new BigDecimal(1234567890);
    Integer replicateNumber = 1;
    PurityReplicateEntity mockReplicate = new PurityReplicateEntity();

    when(replicateRepository.findSingleReplicate(riaKey, replicateNumber)).thenReturn(
        Optional.of(mockReplicate));

    doNothing().when(replicateRepository).deleteByRiaKeyAndReplicateNumber(riaKey, replicateNumber);
    assertDoesNotThrow(() -> purityTestService.deleteSinglePurityReplicate(
        riaKey, replicateNumber, UPDATE_TS));

    verify(replicateRepository, times(1)).deleteByRiaKeyAndReplicateNumber(riaKey, replicateNumber);
  }

  @Test
  @DisplayName("Delete a single replicate should throw exception when not found")
  void deletePurityReplicate_shouldThrowExceptionIfNotFound() {
    Integer replicateNumber = 1;

    when(replicateRepository.findSingleReplicate(riaKey, replicateNumber)).thenReturn(
        Optional.empty());

    assertThrows(InvalidTestActivityKeyException.class,
        () -> purityTestService.deleteSinglePurityReplicate(riaKey, replicateNumber, UPDATE_TS));

    verify(replicateRepository, never()).deleteByRiaKeyAndReplicateNumber(any(), any());
  }

  @Test
  void deletePurityReplicates_shouldSucceed() {
    List<Integer> replicateNumbers = List.of(1, 2, 3);

    List<PurityReplicateEntity> mockFoundReplicates = List.of(new PurityReplicateEntity());
    when(replicateRepository.findByRiaKeyAndReplicateNumbers(riaKey, replicateNumbers))
        .thenReturn(mockFoundReplicates);

    doNothing().when(replicateRepository).deleteByRiaKeyAndReplicateNumbers(
        riaKey, replicateNumbers);
    assertDoesNotThrow(() -> purityTestService.deletePurityReplicates(
        riaKey, replicateNumbers, UPDATE_TS));

    verify(replicateRepository, times(1))
        .deleteByRiaKeyAndReplicateNumbers(riaKey, replicateNumbers);
  }

  @Test
  void deletePurityReplicates_shouldThrowExceptionIfNotFound() {
    List<Integer> replicateNumbers = List.of(4, 5, 6);

    when(replicateRepository.findByRiaKeyAndReplicateNumbers(riaKey, replicateNumbers))
        .thenReturn(Collections.emptyList());

    assertThrows(InvalidTestActivityKeyException.class, () -> {
      purityTestService.deletePurityReplicates(riaKey, replicateNumbers, UPDATE_TS);
    });

    verify(replicateRepository, never())
        .deleteByRiaKeyAndReplicateNumbers(any(), any());
  }

  @Test
  @DisplayName("Delete successfully when debris exists")
  void deletePurityDebris_shouldSucceed() {
    DebrisId id = new DebrisId(riaKey, replicateNumber, debrisRank);
    PurityDebrisEntity existingDebris = new PurityDebrisEntity();
    existingDebris.setId(id);

    when(debrisRepository.findByIdRiaKeyAndIdReplicateNumberAndIdDebrisRank(
        riaKey, replicateNumber, debrisRank)).thenReturn(Optional.of(existingDebris));

    doNothing().when(debrisRepository).deleteByRank(riaKey, replicateNumber, debrisRank);
    when(debrisRepository.shiftRanksDown(riaKey, replicateNumber, debrisRank)).thenReturn(1);

    assertDoesNotThrow(() -> purityTestService.deletePurityDebris(
        riaKey, replicateNumber, debrisRank, UPDATE_TS));
  }

  @Test
  @DisplayName("Delete debris should throw an exception when not found")
  void deletePurityDebris_shouldThrowIfNotFound() {
    when(debrisRepository.findByIdRiaKeyAndIdReplicateNumberAndIdDebrisRank(
        riaKey, replicateNumber, debrisRank)).thenReturn(Optional.empty());

    assertThrows(InvalidTestActivityKeyException.class, () ->
        purityTestService.deletePurityDebris(riaKey, replicateNumber, debrisRank, UPDATE_TS));
  }

  @Test
  @DisplayName("autosave - updates the activity under its lock, then the replicates")
  void autosave_updatesActivityThenReplicates() {
    ActivityFormDto activity = new ActivityFormDto(
        "STD", null, null, "comment", LocalDateTime.parse("2013-08-01T00:00:00"));
    PurityAutosaveFormDto dto = new PurityAutosaveFormDto(activity, List.of(new PurityReplicateFormDto(1, null, null, null, 1, null)));
    ActivityEntity updated = new ActivityEntity();
    when(activityService.updateActivityField(riaKey, activity)).thenReturn(updated);
    when(replicateRepository.findByRiaKeyAndReplicateNumbers(riaKey, List.of(1)))
        .thenReturn(List.of());

    assertEquals(updated, purityTestService.autosave(riaKey, dto));
    verify(replicateRepository).saveAll(anyList());
    InOrder order = inOrder(activityService);
    order.verify(activityService).updateActivityField(riaKey, activity);
    order.verify(activityService).assertTestEditable(riaKey);
  }

  @Test
  @DisplayName("autosave - a lock conflict writes no replicates")
  void autosave_conflict_writesNoReplicates() {
    ActivityFormDto activity = new ActivityFormDto(
        "STD", null, null, "comment", LocalDateTime.parse("2013-08-01T00:00:00"));
    PurityAutosaveFormDto dto = new PurityAutosaveFormDto(activity, List.of(new PurityReplicateFormDto(1, null, null, null, 1, null)));
    when(activityService.updateActivityField(riaKey, activity))
        .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "stale"));

    assertThrows(ResponseStatusException.class, () -> purityTestService.autosave(riaKey, dto));
    verify(replicateRepository, never()).saveAll(anyList());
  }

  @Test
  @DisplayName("autosave - a completed test writes nothing")
  void autosave_completedTest_writesNothing() {
    PurityAutosaveFormDto dto = new PurityAutosaveFormDto(new ActivityFormDto(
        "STD", null, null, "comment", LocalDateTime.parse("2013-08-01T00:00:00")),
        List.of(new PurityReplicateFormDto(1, null, null, null, 1, null)));
    doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "completed"))
        .when(activityService).assertTestEditable(riaKey);

    assertThrows(ResponseStatusException.class, () -> purityTestService.autosave(riaKey, dto));
    InOrder order = inOrder(activityService);
    order.verify(activityService).updateActivityField(riaKey, dto.activity());
    order.verify(activityService).assertTestEditable(riaKey);
    verify(replicateRepository, never()).saveAll(anyList());
  }

  @Test
  @DisplayName("debris - a completed test writes nothing")
  void debris_completedTest_writesNothing() {
    doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "completed"))
        .when(activityService).assertTestEditable(riaKey);

    assertThrows(ResponseStatusException.class,
        () -> purityTestService.updateDebris(riaKey, List.of(), UPDATE_TS));
    assertThrows(ResponseStatusException.class,
        () -> purityTestService.deletePurityDebris(riaKey, 1, 1, UPDATE_TS));
    verify(debrisRepository, never()).saveAll(anyList());
    InOrder order = inOrder(activityService);
    order.verify(activityService).touchActivityAndGetTimestampOrConflict(riaKey, UPDATE_TS);
    order.verify(activityService).assertTestEditable(riaKey);
    order.verify(activityService).touchActivityAndGetTimestampOrConflict(riaKey, UPDATE_TS);
    order.verify(activityService).assertTestEditable(riaKey);
  }

  @Test
  @DisplayName("delete replicates - a completed test deletes nothing (#2842)")
  void deleteReplicates_completedTest_deletesNothing() {
    doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "completed"))
        .when(activityService).assertTestEditable(riaKey);

    // 409 specifically: without the guard these throw 404 (no replicate found) instead.
    assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
        () -> purityTestService.deletePurityReplicates(riaKey, List.of(1, 2), UPDATE_TS)).getStatusCode());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
        () -> purityTestService.deleteSinglePurityReplicate(riaKey, 1, UPDATE_TS)).getStatusCode());
    verify(replicateRepository, never()).deleteByRiaKeyAndReplicateNumbers(any(), any());
    verify(replicateRepository, never()).deleteByRiaKeyAndReplicateNumber(any(), any());
  }

  @Test
  @DisplayName("stale updateTimestamp - nothing is deleted or saved")
  void staleTimestamp_conflict_writesNothing() {
    when(activityService.touchActivityAndGetTimestampOrConflict(riaKey, UPDATE_TS))
        .thenThrow(new ca.bc.gov.oracleapi.exception.EditConflictException(
            ca.bc.gov.oracleapi.exception.EditConflictException.DEFAULT_MESSAGE));

    assertThrows(ca.bc.gov.oracleapi.exception.EditConflictException.class,
        () -> purityTestService.deletePurityReplicates(riaKey, List.of(1, 2), UPDATE_TS));
    assertThrows(ca.bc.gov.oracleapi.exception.EditConflictException.class,
        () -> purityTestService.deleteSinglePurityReplicate(riaKey, 1, UPDATE_TS));
    assertThrows(ca.bc.gov.oracleapi.exception.EditConflictException.class,
        () -> purityTestService.updateDebris(riaKey, List.of(), UPDATE_TS));
    assertThrows(ca.bc.gov.oracleapi.exception.EditConflictException.class,
        () -> purityTestService.deletePurityDebris(riaKey, 1, 1, UPDATE_TS));
    verify(replicateRepository, never()).deleteByRiaKeyAndReplicateNumbers(any(), any());
    verify(replicateRepository, never()).deleteByRiaKeyAndReplicateNumber(any(), any());
    verify(debrisRepository, never()).saveAll(anyList());
  }
}
