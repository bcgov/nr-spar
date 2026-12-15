package ca.bc.gov.backendstartapi.service;

import ca.bc.gov.backendstartapi.config.SparLog;
import ca.bc.gov.backendstartapi.dto.SeedlotOverrideDto;
import ca.bc.gov.backendstartapi.entity.SeedlotOverrideTypeEntity;
import ca.bc.gov.backendstartapi.entity.embeddable.AuditInformation;
import ca.bc.gov.backendstartapi.entity.seedlot.Seedlot;
import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotOverride;
import ca.bc.gov.backendstartapi.mapper.SeedlotOverrideMapper;
import ca.bc.gov.backendstartapi.repository.SeedlotOverrideRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotOverrideTypeRepository;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Reads a seedlot's overrides as DTOs and applies a list of them to a seedlot. */
@Service
@RequiredArgsConstructor
public class SeedlotOverrideService {

  private final SeedlotOverrideRepository seedlotOverrideRepository;
  private final SeedlotOverrideTypeRepository seedlotOverrideTypeRepository;
  private final SeedlotOverrideMapper seedlotOverrideMapper;

  /**
   * The seedlot's overrides, ordered by type code.
   *
   * @param seedlotNumber the seedlot
   * @return its overrides; empty if it has none
   */
  public List<SeedlotOverrideDto> getOverrides(@NonNull String seedlotNumber) {
    return seedlotOverrideRepository.findAllBySeedlot_id(seedlotNumber).stream()
        .map(seedlotOverrideMapper::toDto)
        .sorted(Comparator.comparing(SeedlotOverrideDto::overrideTypeCode))
        .toList();
  }

  /**
   * Makes the seedlot's overrides match the list: each type in it is updated in place or added,
   * and each type the seedlot has that is not in it is removed. The list should already be
   * validated (known types, no type twice, a comment for each), as {@link
   * SeedlotFormValidationService} does.
   *
   * @param seedlot the seedlot to change
   * @param overrides the overrides it should have; null leaves them unchanged, for callers that do
   *     not send overrides
   * @param userId the user making the change
   */
  public void applyOverrides(
      @NonNull Seedlot seedlot, List<SeedlotOverrideDto> overrides, @NonNull String userId) {
    if (overrides == null) {
      return;
    }
    Map<String, SeedlotOverride> existing = new HashMap<>();
    List<SeedlotOverride> stored = seedlotOverrideRepository.findAllBySeedlot_id(seedlot.getId());
    for (SeedlotOverride override : stored) {
      existing.put(override.getOverrideType().getOverrideTypeCode(), override);
    }

    Set<String> kept = new HashSet<>();
    for (SeedlotOverrideDto dto : overrides) {
      String code = dto.overrideTypeCode().strip();
      String comment = dto.overrideComment().strip();
      SeedlotOverride current = existing.get(code);
      if (current == null) {
        SeedlotOverride added =
            new SeedlotOverride(seedlot, findType(code), comment, new AuditInformation(userId));
        existing.put(code, seedlotOverrideRepository.save(added));
      } else if (!comment.equals(current.getOverrideComment())) {
        // The seedlot already has this type: update it in place rather than adding a second row,
        // so its history stays on one override.
        current.setOverrideComment(comment);
        current.getAuditInformation().setUpdateUserId(userId);
        seedlotOverrideRepository.save(current);
      }
      kept.add(code);
    }

    List<SeedlotOverride> removed =
        existing.entrySet().stream()
            .filter(entry -> !kept.contains(entry.getKey()))
            .map(Map.Entry::getValue)
            .toList();
    seedlotOverrideRepository.deleteAll(removed);
    SparLog.info(
        "Seedlot {} overrides set to {}, removed {}",
        seedlot.getId(),
        kept,
        removed.stream().map(o -> o.getOverrideType().getOverrideTypeCode()).toList());
  }

  private SeedlotOverrideTypeEntity findType(String code) {
    return seedlotOverrideTypeRepository
        .findById(code)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Unknown override type: " + code));
  }
}
