package ca.bc.gov.oracleapi.service.consep;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.bc.gov.oracleapi.dto.consep.GerminatorTrayCreateDto;
import ca.bc.gov.oracleapi.dto.consep.GerminatorTrayDeleteContentDto;
import ca.bc.gov.oracleapi.entity.consep.ActivityEntity;
import ca.bc.gov.oracleapi.entity.consep.GerminatorTrayEntity;
import ca.bc.gov.oracleapi.entity.consep.TestResultEntity;
import ca.bc.gov.oracleapi.exception.EditConflictException;
import ca.bc.gov.oracleapi.mapper.GermCountMapperImpl;
import ca.bc.gov.oracleapi.repository.consep.ActivityRepository;
import ca.bc.gov.oracleapi.repository.consep.GerminatorTrayRepository;
import ca.bc.gov.oracleapi.repository.consep.TestResultRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Verifies that multi-record tray operations roll back earlier writes on a conflict. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:germinatortrayrollbacktestdb;"
        + "MODE=Oracle;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.sql.init.mode=always",
    "spring.sql.init.schema-locations=classpath:schema-consep-only.sql"
})
@Import({
    GerminatorTrayService.class,
    TestResultService.class,
    ActivityService.class,
    GermCountMapperImpl.class
})
class GerminatorTrayRollbackIntegrationTest {

  private static final LocalDateTime FIRST_TIMESTAMP =
      LocalDateTime.of(2026, 4, 1, 10, 0);
  private static final LocalDateTime SECOND_TIMESTAMP =
      LocalDateTime.of(2026, 4, 1, 11, 0);

  @Autowired
  private GerminatorTrayService germinatorTrayService;

  @Autowired
  private TestResultService testResultService;

  @Autowired
  private ActivityRepository activityRepository;

  @Autowired
  private TestResultRepository testResultRepository;

  @Autowired
  private GerminatorTrayRepository germinatorTrayRepository;

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void deleteTray_conflictOnLaterActivity_rollsBackEarlierUpdates() {
    ActivityEntity firstActivity = createActivity(FIRST_TIMESTAMP);
    ActivityEntity secondActivity = createActivity(SECOND_TIMESTAMP);
    GerminatorTrayEntity tray = createTray();
    createTestResult(firstActivity, tray, FIRST_TIMESTAMP);
    createTestResult(secondActivity, tray, SECOND_TIMESTAMP);

    List<GerminatorTrayDeleteContentDto> contents = List.of(
        new GerminatorTrayDeleteContentDto(firstActivity.getRiaKey(), FIRST_TIMESTAMP),
        new GerminatorTrayDeleteContentDto(
            secondActivity.getRiaKey(), SECOND_TIMESTAMP.minusSeconds(1)));

    assertThatThrownBy(() -> germinatorTrayService.deleteTray(
        tray.getGerminatorTrayId(), tray.getRevisionCount(), contents))
        .isInstanceOfSatisfying(EditConflictException.class, exception ->
            assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));

    assertThat(germinatorTrayRepository.findById(tray.getGerminatorTrayId())).isPresent();
    assertThat(testResultRepository.countByGerminatorTrayId(tray.getGerminatorTrayId()))
        .isEqualTo(2);
    assertActivityUnchanged(firstActivity.getRiaKey(), FIRST_TIMESTAMP);
    assertActivityUnchanged(secondActivity.getRiaKey(), SECOND_TIMESTAMP);
    assertTestResultUnchanged(firstActivity.getRiaKey(), tray.getGerminatorTrayId(),
        FIRST_TIMESTAMP);
    assertTestResultUnchanged(secondActivity.getRiaKey(), tray.getGerminatorTrayId(),
        SECOND_TIMESTAMP);
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void assignGerminatorTrays_conflictOnLaterActivity_rollsBackEarlierTimestampTouch() {
    ActivityEntity firstActivity = createActivity(FIRST_TIMESTAMP);
    ActivityEntity secondActivity = createActivity(SECOND_TIMESTAMP);
    assertThat(firstActivity.getRiaKey()).isLessThan(secondActivity.getRiaKey());
    createUnassignedTestResult(firstActivity, FIRST_TIMESTAMP);
    createUnassignedTestResult(secondActivity, SECOND_TIMESTAMP);
    long trayCountBefore = germinatorTrayRepository.count();

    List<GerminatorTrayCreateDto> requests = List.of(
        new GerminatorTrayCreateDto(
            "G10", secondActivity.getRiaKey(), null, SECOND_TIMESTAMP.minusSeconds(1)),
        new GerminatorTrayCreateDto("G10", firstActivity.getRiaKey(), null, FIRST_TIMESTAMP));

    assertThatThrownBy(() -> testResultService.assignGerminatorTrays(requests))
        .isInstanceOfSatisfying(EditConflictException.class, exception ->
            assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));

    assertActivityUnchanged(firstActivity.getRiaKey(), FIRST_TIMESTAMP);
    assertActivityUnchanged(secondActivity.getRiaKey(), SECOND_TIMESTAMP);
    assertTestResultUnassignedAndUnchanged(firstActivity.getRiaKey(), FIRST_TIMESTAMP);
    assertTestResultUnassignedAndUnchanged(secondActivity.getRiaKey(), SECOND_TIMESTAMP);
    assertThat(germinatorTrayRepository.count()).isEqualTo(trayCountBefore);
  }

  private ActivityEntity createActivity(LocalDateTime updateTimestamp) {
    ActivityEntity activity = new ActivityEntity();
    activity.setActivityTypeCode("G10");
    activity.setUpdateTimestamp(updateTimestamp);
    return activityRepository.saveAndFlush(activity);
  }

  private GerminatorTrayEntity createTray() {
    GerminatorTrayEntity tray = new GerminatorTrayEntity();
    tray.setActivityTypeCd("G10");
    tray.setDateCreated(LocalDateTime.of(2026, 4, 1, 9, 0));
    tray.setRevisionCount(0L);
    return germinatorTrayRepository.saveAndFlush(tray);
  }

  private void createTestResult(
      ActivityEntity activity,
      GerminatorTrayEntity tray,
      LocalDateTime updateTimestamp
  ) {
    TestResultEntity testResult = new TestResultEntity();
    testResult.setRiaKey(activity.getRiaKey());
    testResult.setGerminatorTrayId(tray.getGerminatorTrayId());
    testResult.setUpdateTimestamp(updateTimestamp);
    testResultRepository.saveAndFlush(testResult);
  }

  private void createUnassignedTestResult(
      ActivityEntity activity,
      LocalDateTime updateTimestamp
  ) {
    TestResultEntity testResult = new TestResultEntity();
    testResult.setRiaKey(activity.getRiaKey());
    testResult.setActivityType(activity.getActivityTypeCode());
    testResult.setUpdateTimestamp(updateTimestamp);
    testResultRepository.saveAndFlush(testResult);
  }

  private void assertActivityUnchanged(
      BigDecimal riaKey,
      LocalDateTime expectedTimestamp
  ) {
    ActivityEntity activity = activityRepository.findById(riaKey).orElseThrow();
    assertThat(activity.getUpdateTimestamp()).isEqualTo(expectedTimestamp);
  }

  private void assertTestResultUnchanged(
      BigDecimal riaKey,
      Integer expectedTrayId,
      LocalDateTime expectedTimestamp
  ) {
    TestResultEntity testResult = testResultRepository.findById(riaKey).orElseThrow();
    assertThat(testResult.getGerminatorTrayId()).isEqualTo(expectedTrayId);
    assertThat(testResult.getUpdateTimestamp()).isEqualTo(expectedTimestamp);
  }

  private void assertTestResultUnassignedAndUnchanged(
      BigDecimal riaKey,
      LocalDateTime expectedTimestamp
  ) {
    TestResultEntity testResult = testResultRepository.findById(riaKey).orElseThrow();
    assertThat(testResult.getGerminatorTrayId()).isNull();
    assertThat(testResult.getUpdateTimestamp()).isEqualTo(expectedTimestamp);
  }
}
