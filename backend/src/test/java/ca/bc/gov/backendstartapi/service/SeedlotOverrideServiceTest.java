package ca.bc.gov.backendstartapi.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ca.bc.gov.backendstartapi.dto.SeedlotOverrideDto;
import ca.bc.gov.backendstartapi.entity.SeedlotOverrideTypeEntity;
import ca.bc.gov.backendstartapi.entity.embeddable.AuditInformation;
import ca.bc.gov.backendstartapi.entity.embeddable.EffectiveDateRange;
import ca.bc.gov.backendstartapi.entity.seedlot.Seedlot;
import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotOverride;
import ca.bc.gov.backendstartapi.mapper.SeedlotOverrideMapper;
import ca.bc.gov.backendstartapi.repository.SeedlotOverrideRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotOverrideTypeRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class SeedlotOverrideServiceTest {

  private static final EffectiveDateRange DATE_RANGE =
      new EffectiveDateRange(LocalDate.now().minusDays(1), LocalDate.now().plusYears(1));
  private static final SeedlotOverrideTypeEntity BEC =
      overrideType("BEC", "BEC Data Override", DATE_RANGE);
  private static final SeedlotOverrideTypeEntity RSC =
      overrideType("RSC", "Registration Status Changed", DATE_RANGE);
  private static final SeedlotOverrideTypeEntity SLC =
      overrideType("SLC", "Seed Lot Cancelled", DATE_RANGE);

  @Mock SeedlotOverrideRepository seedlotOverrideRepository;
  @Mock SeedlotOverrideTypeRepository seedlotOverrideTypeRepository;

  private SeedlotOverrideService service;
  private Seedlot seedlot;

  @BeforeEach
  void setup() {
    service =
        new SeedlotOverrideService(
            seedlotOverrideRepository,
            seedlotOverrideTypeRepository,
            Mappers.getMapper(SeedlotOverrideMapper.class));
    seedlot = new Seedlot("53001");
  }

  private SeedlotOverride stored(SeedlotOverrideTypeEntity type, String comment) {
    return new SeedlotOverride(seedlot, type, comment, new AuditInformation("user1"));
  }

  @SuppressWarnings("unchecked")
  private List<SeedlotOverride> captureDeleted() {
    ArgumentCaptor<List<SeedlotOverride>> deleted = ArgumentCaptor.forClass(List.class);
    verify(seedlotOverrideRepository).deleteAll(deleted.capture());
    return deleted.getValue();
  }

  @Test
  @DisplayName("getOverrides maps the rows and orders them by type code")
  void getOverrides_mapsAndSortsByType() {
    when(seedlotOverrideRepository.findAllBySeedlot_id("53001"))
        .thenReturn(List.of(stored(RSC, "Accepted by TSC"), stored(BEC, "Spans two zones")));

    List<SeedlotOverrideDto> result = service.getOverrides("53001");

    assertEquals(
        List.of(
            new SeedlotOverrideDto("BEC", "BEC Data Override", "Spans two zones"),
            new SeedlotOverrideDto("RSC", "Registration Status Changed", "Accepted by TSC")),
        result);
  }

  @Test
  @DisplayName("applyOverrides with null leaves the overrides unchanged")
  void applyOverrides_null_leavesUnchanged() {
    service.applyOverrides(seedlot, null, "user2");

    verifyNoInteractions(seedlotOverrideRepository, seedlotOverrideTypeRepository);
  }

  @Test
  @DisplayName("applyOverrides updates in place, adds and removes to match the list")
  void applyOverrides_updatesAddsAndRemoves() {
    SeedlotOverride bec = stored(BEC, "First reason");
    SeedlotOverride slc = stored(SLC, "Cancelled");
    when(seedlotOverrideRepository.findAllBySeedlot_id("53001")).thenReturn(List.of(bec, slc));
    when(seedlotOverrideTypeRepository.findById("RSC")).thenReturn(Optional.of(RSC));
    when(seedlotOverrideRepository.save(any())).thenAnswer(i -> i.getArgument(0));

    service.applyOverrides(
        seedlot,
        List.of(
            new SeedlotOverrideDto(" BEC ", null, " Second reason "),
            new SeedlotOverrideDto("RSC", null, "Accepted by TSC")),
        "user2");

    // BEC was already on the seedlot: the same row, changed in place.
    assertEquals("Second reason", bec.getOverrideComment());
    assertEquals("user2", bec.getAuditInformation().getUpdateUserId());
    assertEquals("user1", bec.getAuditInformation().getEntryUserId());
    verify(seedlotOverrideRepository).save(bec);

    // RSC is new.
    ArgumentCaptor<SeedlotOverride> saved = ArgumentCaptor.forClass(SeedlotOverride.class);
    verify(seedlotOverrideRepository, times(2)).save(saved.capture());
    SeedlotOverride rsc = saved.getAllValues().get(1);
    assertSame(seedlot, rsc.getSeedlot());
    assertSame(RSC, rsc.getOverrideType());
    assertEquals("Accepted by TSC", rsc.getOverrideComment());
    assertEquals("user2", rsc.getAuditInformation().getEntryUserId());

    // SLC was not in the list.
    assertEquals(List.of(slc), captureDeleted());
  }

  @Test
  @DisplayName("applyOverrides does not touch an override whose comment is unchanged")
  void applyOverrides_unchangedComment_notSaved() {
    SeedlotOverride bec = stored(BEC, "Spans two zones");
    when(seedlotOverrideRepository.findAllBySeedlot_id("53001")).thenReturn(List.of(bec));

    service.applyOverrides(
        seedlot, List.of(new SeedlotOverrideDto("BEC", null, "Spans two zones")), "user2");

    verify(seedlotOverrideRepository, never()).save(any());
    assertEquals("user1", bec.getAuditInformation().getUpdateUserId());
    assertTrue(captureDeleted().isEmpty());
  }

  @Test
  @DisplayName("applyOverrides with an empty list removes every override")
  void applyOverrides_emptyList_removesAll() {
    SeedlotOverride bec = stored(BEC, "Spans two zones");
    when(seedlotOverrideRepository.findAllBySeedlot_id("53001")).thenReturn(List.of(bec));

    service.applyOverrides(seedlot, List.of(), "user2");

    assertEquals(List.of(bec), captureDeleted());
  }

  @Test
  @DisplayName("applyOverrides with an unknown type is a bad request")
  void applyOverrides_unknownType_throws() {
    when(seedlotOverrideRepository.findAllBySeedlot_id("53001")).thenReturn(List.of());
    when(seedlotOverrideTypeRepository.findById("XYZ")).thenReturn(Optional.empty());
    List<SeedlotOverrideDto> overrides = List.of(new SeedlotOverrideDto("XYZ", null, "Why"));

    assertThrows(
        ResponseStatusException.class, () -> service.applyOverrides(seedlot, overrides, "user1"));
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
