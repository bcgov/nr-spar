package ca.bc.gov.oracleapi.repository.consep;

import static org.assertj.core.api.Assertions.assertThat;

import ca.bc.gov.oracleapi.entity.consep.TestResultEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

@DataJpaTest
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb;"
    + "MODE=Oracle;"
    + "DATABASE_TO_UPPER=false;"
    + "DB_CLOSE_DELAY=-1;"
    + "INIT=CREATE SCHEMA IF NOT EXISTS CONSEP",
    "spring.jpa.hibernate.ddl-auto=none",
    "spring.sql.init.mode=always"
})
class TestResultRepositoryTest {

  @Autowired
  private TestResultRepository testResultRepository;

  @Autowired
  private TestEntityManager entityManager;

  @Test
  void whenUpdateTestResultStatusToCompleted_thenTestCompleteIndIsUpdated() {
    BigDecimal riaKey = BigDecimal.valueOf(1001);
    TestResultEntity entity = new TestResultEntity();
    entity.setRiaKey(riaKey);
    entity.setTestCompleteInd(0);
    entityManager.persist(entity);
    entityManager.flush();

    testResultRepository.updateTestResultStatusToCompleted(riaKey);

    entityManager.clear();

    Optional<TestResultEntity> updatedEntity = testResultRepository.findById(riaKey);
    assertThat(updatedEntity).isPresent();
    assertThat(updatedEntity.get().getTestCompleteInd()).isEqualTo(1);
  }

  @Test
  void whenUpdateTestResultStatusToAccepted_thenAcceptResultIndIsUpdated() {
    BigDecimal riaKey = BigDecimal.valueOf(1002);
    TestResultEntity entity = new TestResultEntity();
    entity.setRiaKey(riaKey);
    entity.setAcceptResult(0);
    entityManager.persist(entity);
    entityManager.flush();

    testResultRepository.updateTestResultStatusToAccepted(riaKey);

    entityManager.clear();

    Optional<TestResultEntity> updatedEntity = testResultRepository.findById(riaKey);
    assertThat(updatedEntity).isPresent();
    assertThat(updatedEntity.get().getAcceptResult()).isEqualTo(1);
  }

  @Test
  void updateGerminationTestHeader_locksOnANeverStampedRow() {
    BigDecimal riaKey = BigDecimal.valueOf(1003);
    TestResultEntity entity = new TestResultEntity();
    entity.setRiaKey(riaKey);
    entityManager.persist(entity);
    entityManager.flush();

    int first = testResultRepository.updateGerminationTestHeader(
        riaKey, 0, 0, null, 0, 0, null, null, "STD", null);
    // The first save stamped the row, so another writer still holding the null loses.
    int second = testResultRepository.updateGerminationTestHeader(
        riaKey, 0, 0, null, 0, 0, null, null, "STD", null);

    assertThat(first).isEqualTo(1);
    assertThat(second).isZero();
    entityManager.clear();
    assertThat(testResultRepository.findById(riaKey).get().getUpdateTimestamp()).isNotNull();
  }

  private void tolerance(int key, String veg, String effective, String expiry, String min,
      String max, String pct) {
    entityManager.getEntityManager().createNativeQuery(
        "INSERT INTO CONSEP.CNS_T_TEST_TOLERANCE VALUES (?, 'G10', 'STD', ?, ?, ?, ?, ?, ?)")
        .setParameter(1, key).setParameter(2, veg)
        .setParameter(3, java.sql.Date.valueOf(effective))
        .setParameter(4, expiry == null ? null : java.sql.Date.valueOf(expiry))
        .setParameter(5, new BigDecimal(min)).setParameter(6, new BigDecimal(max))
        .setParameter(7, new BigDecimal(pct))
        .executeUpdate();
  }

  @Test
  void findTolerancePct_speciesRowFirst_openExpiry_otherSpeciesIgnored() {
    tolerance(1, null, "2000-01-01", null, "0", "100", "10");
    tolerance(2, "SX", "2000-01-01", null, "90", "100", "8");
    tolerance(3, "FDC", "2000-01-01", null, "0", "100", "5");
    LocalDateTime end = LocalDateTime.of(2026, 5, 1, 12, 0);

    // SX's own row first, then the all-species one; never the FDC row
    assertThat(testResultRepository.findTolerancePct("G10", "STD", "SX", end,
        new BigDecimal("95"))).containsExactly(new BigDecimal("8.00"), new BigDecimal("10.00"));
    // SX outside its 90-100 band falls back to the all-species row
    assertThat(testResultRepository.findTolerancePct("G10", "STD", "SX", end,
        new BigDecimal("50"))).containsExactly(new BigDecimal("10.00"));
    // expired / not yet effective rows do not apply
    assertThat(testResultRepository.findTolerancePct("G10", "STD", "SX",
        LocalDateTime.of(1999, 1, 1, 0, 0), new BigDecimal("95"))).isEmpty();
  }
}
