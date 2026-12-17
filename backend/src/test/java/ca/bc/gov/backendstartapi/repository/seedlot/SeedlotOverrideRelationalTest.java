package ca.bc.gov.backendstartapi.repository.seedlot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.bc.gov.backendstartapi.entity.SeedlotOverrideTypeEntity;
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
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@Transactional
class SeedlotOverrideRelationalTest extends SeedlotEntityRelationalTest {

  private final SeedlotOverrideRepository seedlotOverrideRepository;
  private final SeedlotOverrideTypeRepository seedlotOverrideTypeRepository;
  private final TestEntityManager entityManager;

  @Autowired
  protected SeedlotOverrideRelationalTest(
      SeedlotRepository seedlotRepository,
      GeneticClassRepository geneticClassRepository,
      GeneticWorthRepository geneticWorthRepository,
      SeedlotSourceRepository seedlotSourceRepository,
      SeedlotStatusRepository seedlotStatusRepository,
      SeedlotOverrideRepository seedlotOverrideRepository,
      SeedlotOverrideTypeRepository seedlotOverrideTypeRepository,
      TestEntityManager entityManager) {
    super(
        seedlotRepository,
        geneticClassRepository,
        geneticWorthRepository,
        seedlotSourceRepository,
        seedlotStatusRepository);
    this.seedlotOverrideRepository = seedlotOverrideRepository;
    this.seedlotOverrideTypeRepository = seedlotOverrideTypeRepository;
    this.entityManager = entityManager;
  }

  private SeedlotOverrideTypeEntity createType(String code) {
    var dateRange =
        new EffectiveDateRange(LocalDate.now().minusDays(1), LocalDate.now().plusDays(1));
    return seedlotOverrideTypeRepository.saveAndFlush(
        overrideType(code, code + " override", dateRange));
  }

  private SeedlotOverride saveOverride(
      Seedlot seedlot, SeedlotOverrideTypeEntity type, String comment) {
    return seedlotOverrideRepository.saveAndFlush(
        new SeedlotOverride(seedlot, type, comment, new AuditInformation("user1")));
  }

  @Test
  void findAllBySeedlot_returnsOnlyThatSeedlotsOverridesWithTheirType() {
    Seedlot seedlot = createSeedlot("53001");
    saveOverride(seedlot, createType("BEC"), "Spans two zones");
    saveOverride(seedlot, createType("RSC"), "Accepted by TSC");
    entityManager.clear();

    var overrides = seedlotOverrideRepository.findAllBySeedlot_id("53001");

    assertEquals(2, overrides.size());
    assertTrue(
        overrides.stream()
            .anyMatch(o -> "BEC override".equals(o.getOverrideType().getDescription())));
    assertTrue(seedlotOverrideRepository.findAllBySeedlot_id("53002").isEmpty());
  }

  @Test
  void save_existingOverride_updatesRowInPlace() {
    Seedlot seedlot = createSeedlot("53003");
    SeedlotOverride first = saveOverride(seedlot, createType("BEC"), "First reason");
    entityManager.clear();

    SeedlotOverride loaded = seedlotOverrideRepository.findById(first.getId()).orElseThrow();
    loaded.setOverrideComment("Second reason");
    loaded.getAuditInformation().setUpdateUserId("user2");
    seedlotOverrideRepository.saveAndFlush(loaded);
    entityManager.clear();

    var overrides = seedlotOverrideRepository.findAllBySeedlot_id("53003");
    assertEquals(1, overrides.size());
    SeedlotOverride updated = overrides.get(0);
    assertEquals(first.getId(), updated.getId());
    assertEquals("Second reason", updated.getOverrideComment());
    assertEquals("user1", updated.getAuditInformation().getEntryUserId());
    assertEquals("user2", updated.getAuditInformation().getUpdateUserId());
    assertEquals(1, updated.getRevisionCount());
  }

  @Test
  void delete_removesOnlyThatRow() {
    Seedlot seedlot = createSeedlot("53004");
    SeedlotOverride bec = saveOverride(seedlot, createType("BEC"), "Spans two zones");
    saveOverride(seedlot, createType("RSC"), "Accepted by TSC");

    seedlotOverrideRepository.delete(bec);
    seedlotOverrideRepository.flush();
    entityManager.clear();

    var overrides = seedlotOverrideRepository.findAllBySeedlot_id("53004");
    assertEquals(1, overrides.size());
    assertEquals("RSC", overrides.get(0).getOverrideType().getOverrideTypeCode());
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
