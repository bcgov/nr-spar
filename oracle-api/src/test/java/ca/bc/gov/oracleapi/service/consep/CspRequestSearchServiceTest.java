package ca.bc.gov.oracleapi.service.consep;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import ca.bc.gov.oracleapi.dto.consep.CspRequestSearchResponseDto;
import ca.bc.gov.oracleapi.dto.consep.CspRequestView;
import ca.bc.gov.oracleapi.entity.consep.SeedlotOwnerQuantityEntity;
import ca.bc.gov.oracleapi.entity.consep.idclass.SeedlotOwnerQuantityId;
import ca.bc.gov.oracleapi.mapper.CspRequestSearchMapperImpl;
import ca.bc.gov.oracleapi.repository.consep.CspRequestActualSearchRepository;
import ca.bc.gov.oracleapi.repository.consep.CspRequestOwnerSearchRepository;
import ca.bc.gov.oracleapi.repository.consep.CspRequestPlannedSearchRepository;
import ca.bc.gov.oracleapi.search.Criterion;
import ca.bc.gov.oracleapi.search.FilterGroup;
import ca.bc.gov.oracleapi.search.FilterGroup.Logic;
import ca.bc.gov.oracleapi.search.PageResponse;
import ca.bc.gov.oracleapi.search.SearchOperator;
import ca.bc.gov.oracleapi.search.SearchRequest;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

/** Runs real searches against H2 (Oracle mode) to prove the generated queries are correct. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:cspsearchtestdb;MODE=Oracle;DB_CLOSE_DELAY=-1",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.sql.init.mode=always",
      "spring.sql.init.schema-locations=classpath:schema-consep-only.sql,"
          + "classpath:schema-csp-request-search.sql"
    })
class CspRequestSearchServiceTest {

  @Autowired private TestEntityManager em;
  @Autowired private CspRequestPlannedSearchRepository plannedRepository;
  @Autowired private CspRequestActualSearchRepository actualRepository;
  @Autowired private CspRequestOwnerSearchRepository ownerRepository;

  private CspRequestSearchService service;

  @BeforeEach
  void setUp() {
    var mapper = JsonMapper.builder().findAndAddModules().build();
    var config = new CspRequestSearchSchemaConfig();
    service =
        new CspRequestSearchService(
            plannedRepository,
            actualRepository,
            ownerRepository,
            config.cspRequestPlannedSearchSchema(mapper),
            config.cspRequestActualSearchSchema(mapper),
            config.cspRequestOwnerSearchSchema(mapper),
            new CspRequestSearchMapperImpl());

    LocalDateTime planned = LocalDateTime.of(2025, 3, 1, 0, 0);
    LocalDateTime actual = LocalDateTime.of(2025, 4, 1, 0, 0);
    insert("CNS10SEEDPLN", "CSP20250001", 10, "60001", "1001", "PND", planned);
    insert("CNS10SEEDPLN", "CSP20250002", 20, "60002", "1002", "COM", planned);
    insert("CNS10SEEDACT", "CSP20250001", 10, "60001", "1001", "PND", actual);
    insert("CNS10SEEDACT", "CSP20250002", 20, "60002", "1002", "COM", null);
    // One request seedlot with two owners, and one with no recorded owner (outer join).
    insert("CNS10SEEDACT_OWNERS", "CSP20250001", 10, "60001", "1001", "PND", actual);
    insert("CNS10SEEDACT_OWNERS", "CSP20250001", 10, "60001", "1003", "PND", actual);
    insert("CNS10SEEDACT_OWNERS", "CSP20250002", 20, "60002", null, "COM", null);

    owner("60001", "1001");
    owner("60001", "1003");
    owner("60002", "1002");
    em.flush();
  }

  /** The views are read-only entities, so rows go in with plain SQL. */
  private void insert(
      String view, String reqId, int skey, String lot, String owner, String status,
      LocalDateTime received) {
    em.getEntityManager()
        .createNativeQuery(
            "insert into CONSEP." + view
                + " (REQ_ID, REQUEST_SKEY, SEEDLOT_SAMPLE, SEEDLOT_DISPLAY, REQUEST_TYPE_ST,"
                + " SPR_RQST_STATUS_ST, RQST_CLI_NUMBER, RQST_CLI_LOCN_CD,"
                + " CONE_SEED_RCVD_DT) values (?, ?, ?, ?, 'CSP', ?, ?, ?, ?)")
        .setParameter(1, reqId)
        .setParameter(2, skey)
        .setParameter(3, lot)
        .setParameter(4, lot)
        .setParameter(5, status)
        .setParameter(6, owner)
        .setParameter(7, owner == null ? null : "00")
        .setParameter(8, received)
        .executeUpdate();
  }

  private void owner(String lot, String client) {
    SeedlotOwnerQuantityEntity e = new SeedlotOwnerQuantityEntity();
    e.setId(new SeedlotOwnerQuantityId(lot, client, "00"));
    em.persist(e);
  }

  private static Criterion criterion(String field, SearchOperator op, Object... values) {
    return new Criterion(field, op, List.of(values));
  }

  private static SearchRequest req(Criterion... criteria) {
    return new SearchRequest(new FilterGroup(Logic.AND, List.of(criteria), null), null, null, null);
  }

  private static List<String> reqIds(PageResponse<CspRequestSearchResponseDto> page) {
    return page.content().stream().map(CspRequestSearchResponseDto::reqId).toList();
  }

  @Test
  @DisplayName("Planned and actual views filter on their own dates")
  void plannedVsActualDates() {
    var request =
        req(
            criterion(
                "coneSeedRcvdDt",
                SearchOperator.BETWEEN,
                "2025-03-01T00:00:00",
                "2025-03-31T23:59:59.999"));
    assertEquals(
        List.of("CSP20250001", "CSP20250002"),
        reqIds(service.search(CspRequestView.PLANNED, request)));
    assertEquals(List.of(), reqIds(service.search(CspRequestView.ACTUAL, request)));
  }

  @Test
  @DisplayName("Owner view returns one row per owner, including rows with no owner")
  void ownerRowsWithNullOwner() {
    var page = service.search(CspRequestView.OWNERS, new SearchRequest(null, null, null, null));
    assertEquals(List.of("CSP20250001", "CSP20250001", "CSP20250002"), reqIds(page));
    assertEquals(List.of("1001", "1003"), List.of(
        page.content().get(0).rqstCliNumber(), page.content().get(1).rqstCliNumber()));
    assertNull(page.content().get(2).rqstCliNumber());
  }

  @Test
  @DisplayName("Request agency matches any owner of the seedlot")
  void requestAgencyMatchesAnyOwner() {
    var where =
        new FilterGroup(
            Logic.AND,
            List.of(
                criterion("clientNumber", SearchOperator.EQ, "1003"),
                criterion("clientLocnCode", SearchOperator.EQ, "00")),
            null);
    var request =
        new SearchRequest(
            new FilterGroup(
                Logic.AND,
                List.of(new Criterion("seedlotOwners", SearchOperator.EXISTS, null, where)),
                null),
            null,
            null,
            null);
    assertEquals(List.of("CSP20250001"), reqIds(service.search(CspRequestView.ACTUAL, request)));
  }

  @Test
  @DisplayName("Request types and statuses combine as IN lists")
  void typesAndStatuses() {
    var request =
        req(
            criterion("requestTypeSt", SearchOperator.IN, "CSP", "ASP"),
            criterion("sprRqstStatusSt", SearchOperator.IN, "COM"));
    assertEquals(List.of("CSP20250002"), reqIds(service.search(CspRequestView.ACTUAL, request)));
  }
}
