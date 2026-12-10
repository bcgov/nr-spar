package ca.bc.gov.backendstartapi.service;

import static ca.bc.gov.backendstartapi.search.SearchOperator.BETWEEN;
import static ca.bc.gov.backendstartapi.search.SearchOperator.CONTAINS;
import static ca.bc.gov.backendstartapi.search.SearchOperator.EQ;
import static ca.bc.gov.backendstartapi.search.SearchOperator.GTE;
import static ca.bc.gov.backendstartapi.search.SearchOperator.IN;
import static ca.bc.gov.backendstartapi.search.SearchOperator.IS_NOT_NULL;
import static ca.bc.gov.backendstartapi.search.SearchOperator.IS_NULL;
import static ca.bc.gov.backendstartapi.search.SearchOperator.LTE;
import static ca.bc.gov.backendstartapi.search.SearchOperator.NE;
import static ca.bc.gov.backendstartapi.search.SearchOperator.STARTS_WITH;

import ca.bc.gov.backendstartapi.entity.seedlot.Seedlot;
import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotOrchard;
import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotOwnerQuantity;
import ca.bc.gov.backendstartapi.search.SearchSchema;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;

/**
 * Search surface (field whitelist, child tables, sorting) for {@link SeedlotSearchService}.
 * Row-level access stays in the service.
 */
@Configuration
public class SeedlotSearchSchemaConfig {

  /**
   * The complete public search surface for seedlots. Anything not declared here (emails,
   * comments, ...) cannot be filtered or sorted on.
   */
  @Bean
  public SearchSchema<Seedlot> seedlotSearchSchema(ObjectMapper objectMapper) {
    return SearchSchema.forEntity(Seedlot.class)
        .sortableField("seedlotNumber", "id", String.class, EQ, IN, STARTS_WITH)
        .sortableField("status", "seedlotStatus.seedlotStatusCode", String.class, EQ, NE, IN)
        .sortableField(
            "geneticClass", "geneticClass.geneticClassCode", String.class, EQ, IN, IS_NULL)
        .sortableField("species", "vegetationCode", String.class, EQ, IN)
        .sortableField("applicantClientNumber", "applicantClientNumber", String.class, EQ, IN)
        // Search box: generated column (V53) holding seedlot #, species/status codes, class
        // label, client #, location and declared user. Send one CONTAINS per typed word.
        .field("q", "searchText", String.class, CONTAINS)
        // The column is generated lowercase and its trigram index (V53) is on the plain column,
        // so CONTAINS must not wrap it in lower(), or the index is not used. Keep in step.
        .lowercaseColumn("q")
        // Status description, joined at query time so renamed descriptions still match.
        .sortableField("statusDescription", "seedlotStatus.description", String.class, CONTAINS)
        .sortableField("locationCode", "applicantLocationCode", String.class, EQ)
        .sortableField(
            "declaredUserId", "declarationOfTrueInformationUserId", String.class, EQ, IS_NULL)
        .field("intendedForCrownLand", "intendedForCrownLand", Boolean.class, EQ)
        .sortableField(
            "collectionStartDate",
            "collectionStartDate",
            LocalDate.class,
            EQ, GTE, LTE, BETWEEN, IS_NULL, IS_NOT_NULL)
        .sortableField(
            "createdAt", "auditInformation.entryTimestamp", LocalDateTime.class, GTE, LTE, BETWEEN)
        .sortableField(
            "updatedAt", "auditInformation.updateTimestamp", LocalDateTime.class, GTE, LTE, BETWEEN)
        .sortableField(
            "declaredAt",
            "declarationOfTrueInformationTimestamp",
            LocalDateTime.class,
            GTE, LTE, BETWEEN, IS_NULL, IS_NOT_NULL)
        .sortableField(
            "approvedAt",
            "approvedTimestamp",
            LocalDateTime.class,
            GTE, LTE, BETWEEN, IS_NULL, IS_NOT_NULL)
        .child(
            "orchards",
            SeedlotOrchard.class,
            c ->
                c.link("id", "seedlot.id")
                    .field("orchardId", "orchardId", String.class, EQ, IN)
                    .field("isPrimary", "isPrimary", Boolean.class, EQ))
        .child(
            "owners",
            SeedlotOwnerQuantity.class,
            c ->
                c.link("id", "seedlot.id")
                    .field("clientNumber", "ownerClientNumber", String.class, EQ, IN)
                    .field("locationCode", "ownerLocationCode", String.class, EQ)
                    .field("fundingSource", "fundingSourceCode", String.class, EQ, IN))
        .defaultSort(Sort.by(Sort.Direction.DESC, "auditInformation.updateTimestamp"))
        .tiebreaker("id")
        .build(objectMapper);
  }
}
