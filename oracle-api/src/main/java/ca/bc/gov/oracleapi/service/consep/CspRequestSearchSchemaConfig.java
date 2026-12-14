package ca.bc.gov.oracleapi.service.consep;

import static ca.bc.gov.oracleapi.search.SearchOperator.BETWEEN;
import static ca.bc.gov.oracleapi.search.SearchOperator.CONTAINS;
import static ca.bc.gov.oracleapi.search.SearchOperator.EQ;
import static ca.bc.gov.oracleapi.search.SearchOperator.GTE;
import static ca.bc.gov.oracleapi.search.SearchOperator.IN;
import static ca.bc.gov.oracleapi.search.SearchOperator.IS_NOT_NULL;
import static ca.bc.gov.oracleapi.search.SearchOperator.IS_NULL;
import static ca.bc.gov.oracleapi.search.SearchOperator.LTE;
import static ca.bc.gov.oracleapi.search.SearchOperator.STARTS_WITH;

import ca.bc.gov.oracleapi.entity.consep.CspRequestActualSearchEntity;
import ca.bc.gov.oracleapi.entity.consep.CspRequestOwnerSearchEntity;
import ca.bc.gov.oracleapi.entity.consep.CspRequestPlannedSearchEntity;
import ca.bc.gov.oracleapi.entity.consep.CspRequestSearchColumns;
import ca.bc.gov.oracleapi.entity.consep.SeedlotOwnerQuantityEntity;
import ca.bc.gov.oracleapi.search.SearchSchema;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;

/**
 * Search surface (field whitelist, sorting, limits) for {@link CspRequestSearchService}. The three
 * CSP request views share one column list, so they share one declaration.
 */
@Configuration
public class CspRequestSearchSchemaConfig {

  private static final Class<LocalDateTime> DATE_TIME = LocalDateTime.class;
  private static final Class<BigDecimal> DECIMAL = BigDecimal.class;

  private static final String REQ_ID = "reqId";
  private static final String SEEDLOT_SAMPLE = "seedlotSample";
  private static final String SEEDLOT_DISPLAY = "seedlotDisplay";

  /** Most rows an unpaged (export) request may return. */
  static final int UNPAGED_LIMIT = 10_000;

  @Bean
  public SearchSchema<CspRequestPlannedSearchEntity> cspRequestPlannedSearchSchema(
      ObjectMapper objectMapper) {
    return schema(CspRequestPlannedSearchEntity.class, objectMapper);
  }

  @Bean
  public SearchSchema<CspRequestActualSearchEntity> cspRequestActualSearchSchema(
      ObjectMapper objectMapper) {
    return schema(CspRequestActualSearchEntity.class, objectMapper);
  }

  @Bean
  public SearchSchema<CspRequestOwnerSearchEntity> cspRequestOwnerSearchSchema(
      ObjectMapper objectMapper) {
    return schema(CspRequestOwnerSearchEntity.class, objectMapper);
  }

  /**
   * The complete public search surface for CSP requests. API names match the response attributes
   * (and the frontend table's column ids), so sorting needs no mapping.
   */
  private static <E extends CspRequestSearchColumns> SearchSchema<E> schema(
      Class<E> entityType, ObjectMapper objectMapper) {
    return SearchSchema.forEntity(entityType)
        // Request identity
        .field("requestSkey", "requestSkey", Integer.class, EQ, IN)
        .sortableField(REQ_ID, REQ_ID, String.class, EQ, IN)
        .sortableField("requestItem", "requestItem", String.class, EQ, IN)
        .field("itemId", "itemId", String.class, EQ)
        .sortableField("requestTypeSt", "requestTypeSt", String.class, EQ, IN)
        .sortableField("sprRqstStatusSt", "sprRqstStatusSt", String.class, EQ, IN)
        .sortableField("sprRqstStsDsc", "sprRqstStsDsc", String.class, EQ, IN)
        .sortableField("requestYr", "requestYr", Integer.class, EQ, IN, GTE, LTE, BETWEEN)
        .sortableField("priorityDt", "priorityDt", DATE_TIME, IS_NULL, IS_NOT_NULL, GTE, LTE)
        .sortableField("requestComment", "requestComment", String.class, CONTAINS)
        // Seedlot
        .sortableField(SEEDLOT_SAMPLE, SEEDLOT_SAMPLE, String.class, EQ, IN)
        .sortableField(SEEDLOT_DISPLAY, SEEDLOT_DISPLAY, String.class, EQ, IN, STARTS_WITH)
        .sortableField("species", "species", String.class, EQ, IN)
        .sortableField("seedlotClass", "seedlotClass", String.class, EQ, IN)
        .sortableField("noOfContainers", "noOfContainers", DECIMAL, GTE, LTE)
        .sortableField("clctnVolume", "clctnVolume", DECIMAL, GTE, LTE)
        .sortableField("originalSeedQty", "originalSeedQty", DECIMAL, GTE, LTE)
        .sortableField("originalPotentialTrees", "originalPotentialTrees", DECIMAL, GTE, LTE)
        .sortableField("multipleOwner", "multipleOwner", Integer.class, EQ)
        // Clients and funding
        .sortableField("extrctCliNumber", "extrctCliNumber", String.class, EQ, IN)
        .sortableField("extrctCliLocnCd", "extrctCliLocnCd", String.class, EQ)
        .sortableField("extrctCliAcrnm", "extrctCliAcrnm", String.class, EQ)
        .sortableField("extrctCliName", "extrctCliName", String.class, CONTAINS)
        .sortableField("extrctCliCity", "extrctCliCity", String.class, CONTAINS)
        .sortableField("rqstCliNumber", "rqstCliNumber", String.class, EQ, IN)
        .sortableField("rqstCliLocnCd", "rqstCliLocnCd", String.class, EQ)
        .sortableField("rqstCliAcrnm", "rqstCliAcrnm", String.class, EQ)
        .sortableField("rqstCliName", "rqstCliName", String.class, CONTAINS)
        .sortableField("rqstCliCity", "rqstCliCity", String.class, CONTAINS)
        .sortableField("sparFundSrceSt", "sparFundSrceSt", String.class, EQ, IN)
        .sortableField("sparFundSrceDsc", "sparFundSrceDsc", String.class, EQ)
        // Critical dates
        .sortableField("coneSeedRcvdDt", "coneSeedRcvdDt", DATE_TIME, GTE, LTE, BETWEEN)
        .sortableField("registeredDt", "registeredDt", DATE_TIME, GTE, LTE, BETWEEN)
        .sortableField("extrctDt", "extrctDt", DATE_TIME, GTE, LTE, BETWEEN)
        .sortableField("blendedDt", "blendedDt", DATE_TIME, GTE, LTE, BETWEEN)
        .sortableField("testingCmpltDt", "testingCmpltDt", DATE_TIME, GTE, LTE, BETWEEN)
        .sortableField("processDt", "processDt", DATE_TIME, GTE, LTE, BETWEEN)
        .sortableField("processngCmpltDt", "processngCmpltDt", DATE_TIME, GTE, LTE, BETWEEN)
        .sortableField("lngtermStrgStDt", "lngtermStrgStDt", DATE_TIME, GTE, LTE, BETWEEN)
        .sortableField("lstTscCmntDt", "lstTscCmntDt", DATE_TIME, GTE, LTE, BETWEEN)
        // Owners of the seedlot, e.g. "requested by agency X" (any owner, not just the first).
        .child(
            "seedlotOwners",
            SeedlotOwnerQuantityEntity.class,
            c ->
                c.link(SEEDLOT_SAMPLE, "id.seedlotNumber")
                    .field("clientNumber", "id.clientNumber", String.class, EQ, IN)
                    .field("clientLocnCode", "id.clientLocnCode", String.class, EQ))
        // Lot numbers are stored in mixed case ('U' suffix); match them the way users type them.
        .ignoreCase(SEEDLOT_DISPLAY)
        .defaultSort(Sort.by(REQ_ID, SEEDLOT_SAMPLE))
        .tiebreaker("rowKey")
        // CSV export asks for every match in one response.
        .allowUnpaged(UNPAGED_LIMIT)
        .build(objectMapper);
  }
}
