package ca.bc.gov.backendstartapi.repository.seedlot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import ca.bc.gov.backendstartapi.entity.SeedlotOverrideTypeEntity;
import ca.bc.gov.backendstartapi.entity.audit.AuditRevision;
import ca.bc.gov.backendstartapi.entity.embeddable.AuditInformation;
import ca.bc.gov.backendstartapi.entity.embeddable.EffectiveDateRange;
import ca.bc.gov.backendstartapi.entity.seedlot.Seedlot;
import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotOverride;
import ca.bc.gov.backendstartapi.repository.GeneticClassRepository;
import ca.bc.gov.backendstartapi.repository.GeneticWorthRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotOverrideRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotOverrideTypeRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotSourceRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotStatusRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Envers writes history when a transaction commits, so these tests commit for real rather than
 * rolling back like the other relational tests. The context, and with it the in-memory database, is
 * thrown away afterwards so the committed rows can't reach other tests.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DirtiesContext
class SeedlotOverrideHistoryTest extends SeedlotEntityRelationalTest {

  private final SeedlotOverrideRepository seedlotOverrideRepository;
  private final SeedlotOverrideTypeRepository seedlotOverrideTypeRepository;
  private final EntityManager entityManager;
  private final TransactionTemplate tx;

  @Autowired
  SeedlotOverrideHistoryTest(
      SeedlotRepository seedlotRepository,
      GeneticClassRepository geneticClassRepository,
      GeneticWorthRepository geneticWorthRepository,
      SeedlotSourceRepository seedlotSourceRepository,
      SeedlotStatusRepository seedlotStatusRepository,
      SeedlotOverrideRepository seedlotOverrideRepository,
      SeedlotOverrideTypeRepository seedlotOverrideTypeRepository,
      EntityManager entityManager,
      PlatformTransactionManager transactionManager) {
    super(
        seedlotRepository,
        geneticClassRepository,
        geneticWorthRepository,
        seedlotSourceRepository,
        seedlotStatusRepository);
    this.seedlotOverrideRepository = seedlotOverrideRepository;
    this.seedlotOverrideTypeRepository = seedlotOverrideTypeRepository;
    this.entityManager = entityManager;
    this.tx = new TransactionTemplate(transactionManager);
  }

  @AfterEach
  void clearUser() {
    SecurityContextHolder.clearContext();
  }

  private static void logIn(String idirUsername) {
    Jwt jwt =
        Jwt.withTokenValue("token")
            .header("alg", "none")
            .claim("identity_provider", "idir")
            .claim("idir_username", idirUsername)
            .claim("display_name", "Doe, Jane")
            .claim("email", "jane.doe@example.com")
            .build();
    SecurityContextHolder.getContext()
        .setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
  }

  private void createSeedlotAndType(String seedlotNumber, String typeCode) {
    tx.executeWithoutResult(
        status -> {
          createSeedlot(seedlotNumber);
          var dates =
              new EffectiveDateRange(LocalDate.now().minusDays(1), LocalDate.now().plusDays(1));
          seedlotOverrideTypeRepository.save(
              overrideType(typeCode, typeCode + " override", dates));
        });
  }

  /** The seedlot's stored override of one type, if any. Call inside a transaction. */
  private Optional<SeedlotOverride> find(String seedlotNumber, String typeCode) {
    return seedlotOverrideRepository.findAllBySeedlot_id(seedlotNumber).stream()
        .filter(o -> typeCode.equals(o.getOverrideType().getOverrideTypeCode()))
        .findFirst();
  }

  /** Changes the override's comment in place. Call inside a transaction. */
  private void change(SeedlotOverride override, String comment, String userId) {
    override.setOverrideComment(comment);
    override.getAuditInformation().setUpdateUserId(userId);
    seedlotOverrideRepository.saveAndFlush(override);
  }

  /**
   * Adds the override, or changes the existing one of that type in place, in its own committed
   * transaction, and returns its id.
   */
  private UUID put(String seedlotNumber, String typeCode, String comment, String userId) {
    return tx.execute(
        status -> {
          Optional<SeedlotOverride> existing = find(seedlotNumber, typeCode);
          if (existing.isPresent()) {
            change(existing.get(), comment, userId);
            return existing.get().getId();
          }
          Seedlot seedlot = seedlotRepository.findById(seedlotNumber).orElseThrow();
          var type = seedlotOverrideTypeRepository.findById(typeCode).orElseThrow();
          return seedlotOverrideRepository
              .saveAndFlush(
                  new SeedlotOverride(seedlot, type, comment, new AuditInformation(userId)))
              .getId();
        });
  }

  @SuppressWarnings("unchecked")
  private List<Object[]> history(UUID overrideId) {
    return tx.execute(
        status ->
            AuditReaderFactory.get(entityManager)
                .createQuery()
                .forRevisionsOfEntity(SeedlotOverride.class, false, true)
                .add(AuditEntity.id().eq(overrideId))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList());
  }

  @Test
  void addChangeAndRemove_eachWriteHistoryWithUser() {
    createSeedlotAndType("53101", "BEC");

    logIn("ALICE");
    final UUID id = put("53101", "BEC", "First reason", "IDIR@ALICE");
    logIn("BOB");
    put("53101", "BEC", "Second reason", "IDIR@BOB");
    logIn("CAROL");
    tx.executeWithoutResult(
        status -> {
          seedlotOverrideRepository.delete(find("53101", "BEC").orElseThrow());
          seedlotOverrideRepository.flush();
        });

    List<Object[]> rows = history(id);
    assertEquals(3, rows.size());

    assertEquals(RevisionType.ADD, rows.get(0)[2]);
    assertEquals("First reason", ((SeedlotOverride) rows.get(0)[0]).getOverrideComment());
    assertEquals("IDIR@ALICE", ((AuditRevision) rows.get(0)[1]).getUserId());

    assertEquals(RevisionType.MOD, rows.get(1)[2]);
    assertEquals("Second reason", ((SeedlotOverride) rows.get(1)[0]).getOverrideComment());
    assertEquals("IDIR@BOB", ((AuditRevision) rows.get(1)[1]).getUserId());

    // A delete keeps the override as it was, and the revision says who deleted it.
    assertEquals(RevisionType.DEL, rows.get(2)[2]);
    assertEquals("Second reason", ((SeedlotOverride) rows.get(2)[0]).getOverrideComment());
    AuditRevision deleted = (AuditRevision) rows.get(2)[1];
    assertEquals("IDIR@CAROL", deleted.getUserId());
    assertNotNull(deleted.getRevisionTimestamp());
  }

  @Test
  void noLoggedInUser_revisionHasNoUser() {
    createSeedlotAndType("53102", "RSC");

    UUID id = put("53102", "RSC", "Accepted by TSC", "SYSTEM");

    List<Object[]> rows = history(id);
    assertEquals(1, rows.size());
    assertNull(((AuditRevision) rows.get(0)[1]).getUserId());
  }

  @Test
  void failedChange_writesNoHistory() {
    createSeedlotAndType("53103", "SLC");
    UUID id = put("53103", "SLC", "Cancelled", "IDIR@ALICE");

    try {
      tx.executeWithoutResult(
          status -> {
            change(find("53103", "SLC").orElseThrow(), "Changed then rolled back", "IDIR@ALICE");
            throw new IllegalStateException("Fail after the change was flushed");
          });
    } catch (IllegalStateException expected) {
      // The transaction rolled back.
    }

    List<Object[]> rows = history(id);
    assertEquals(1, rows.size());
    assertEquals(RevisionType.ADD, rows.get(0)[2]);
  }

  private static SeedlotOverrideTypeEntity overrideType(
      String code, String description, EffectiveDateRange effectiveDateRange) {
    var type = new SeedlotOverrideTypeEntity();
    type.setOverrideTypeCode(code);
    type.setDescription(description);
    type.setEffectiveDateRange(effectiveDateRange);
    return type;
  }
}
