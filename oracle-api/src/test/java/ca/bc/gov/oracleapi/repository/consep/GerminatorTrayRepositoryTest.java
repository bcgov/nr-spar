package ca.bc.gov.oracleapi.repository.consep;

import static org.assertj.core.api.Assertions.assertThat;

import ca.bc.gov.oracleapi.dto.consep.GerminatorTraySearchResponseDto;
import ca.bc.gov.oracleapi.entity.consep.ActivityEntity;
import ca.bc.gov.oracleapi.entity.consep.GerminationTrayContentsEntity;
import ca.bc.gov.oracleapi.entity.consep.GerminatorTrayEntity;
import ca.bc.gov.oracleapi.entity.consep.TestResultEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:germtrayrepositorytestdb;"
    + "MODE=Oracle;"
    + "DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.sql.init.mode=always",
    "spring.sql.init.schema-locations=classpath:schema-consep-only.sql"
})
class GerminatorTrayRepositoryTest {

  private static final LocalDateTime MIN_DATE = LocalDateTime.of(1900, 1, 1, 0, 0);
  private static final LocalDateTime E1 = LocalDateTime.of(2025, 3, 10, 8, 0);
  private static final LocalDateTime E2 = LocalDateTime.of(2025, 3, 12, 15, 0);

  @Autowired
  private GerminatorTrayRepository repository;

  @Autowired
  private TestEntityManager em;

  private int tray(String type) {
    GerminatorTrayEntity t = new GerminatorTrayEntity();
    t.setActivityTypeCd(type);
    t.setActualStartDate(LocalDateTime.of(2025, 3, 11, 0, 0));
    t.setDateCreated(LocalDateTime.of(2025, 3, 1, 0, 0));
    t.setRevisionCount(0L);
    return em.persistAndFlush(t).getGerminatorTrayId();
  }

  /** One test on a tray: activity (with revised end), test result and a contents row. */
  private void test(int trayId, LocalDate revisedEnd, LocalDateTime entry) {
    ActivityEntity a = new ActivityEntity();
    a.setSeedlotNumber("30350");
    a.setRevisedEndDate(revisedEnd);
    em.persist(a);
    BigDecimal key = a.getRiaKey();
    TestResultEntity tr = new TestResultEntity();
    tr.setRiaKey(key);
    tr.setGerminatorTrayId(trayId);
    em.persist(tr);
    GerminationTrayContentsEntity c = new GerminationTrayContentsEntity();
    c.setRiaSkey(key);
    c.setGerminatorTrayId(trayId);
    c.setActivityTypeCd("G10");
    c.setDateCreated(LocalDateTime.of(2025, 3, 1, 0, 0));
    c.setGerminatorEntry(entry);
    c.setSoakStartDate(entry.minusDays(1));
    em.persist(c);
    em.flush();
  }

  private List<GerminatorTraySearchResponseDto> search(
      List<Integer> ids, LocalDateTime entryFrom, LocalDateTime entryTo) {
    boolean noEntry = entryFrom == null;
    return repository.searchGerminatorTrays(
        ids == null, ids == null ? List.of(-1) : ids, true, List.of(""), true, List.of(""),
        true, null, null, null, noEntry, null, null,
        true, MIN_DATE, MIN_DATE,
        noEntry, noEntry ? MIN_DATE : entryFrom, noEntry ? MIN_DATE : entryTo,
        true, MIN_DATE, MIN_DATE, true, MIN_DATE, MIN_DATE);
  }

  @Test
  void trayLevelFilter_returnsTrayWithoutContents_orderedById() {
    int b = tray("G10");
    int a = tray("G10");
    assertThat(search(List.of(a, b), null, null))
        .extracting(GerminatorTraySearchResponseDto::germinatorTrayId)
        .containsExactly(Math.min(a, b), Math.max(a, b));
    GerminatorTraySearchResponseDto row = search(List.of(a), null, null).get(0);
    assertThat(row.germinatorEntry()).isNull();
    assertThat(row.revisedEndDate()).isNull();
  }

  @Test
  void contentsFilter_matchesEntryRange_andAggregatesAllTests() {
    int t1 = tray("G10");
    int t2 = tray("G10");
    test(t1, LocalDate.of(2025, 4, 1), E1);
    test(t1, LocalDate.of(2025, 4, 9), E2);
    test(t2, LocalDate.of(2025, 5, 1), LocalDateTime.of(2025, 6, 1, 0, 0));

    // "to" is the start of the day after 2025-03-10 -> includes E1 (08:00 on the 10th)
    List<GerminatorTraySearchResponseDto> rows =
        search(null, LocalDateTime.of(2025, 3, 10, 0, 0), LocalDateTime.of(2025, 3, 11, 0, 0));

    assertThat(rows).hasSize(1);
    GerminatorTraySearchResponseDto row = rows.get(0);
    assertThat(row.germinatorTrayId()).isEqualTo(t1);
    // aggregated over both tests of the tray, not just the one that matched the filter
    assertThat(row.germinatorEntry()).isEqualTo(E1);
    assertThat(row.soakStartDate()).isEqualTo(E1.minusDays(1));
    assertThat(row.revisedEndDate()).isEqualTo(LocalDate.of(2025, 4, 9));
  }
}
