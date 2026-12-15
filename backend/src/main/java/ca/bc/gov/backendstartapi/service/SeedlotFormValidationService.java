package ca.bc.gov.backendstartapi.service;

import ca.bc.gov.backendstartapi.config.SparLog;
import ca.bc.gov.backendstartapi.dto.OrchardDto;
import ca.bc.gov.backendstartapi.dto.SeedPlanZoneDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormCollectionDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormCollectionDtoClassB;
import ca.bc.gov.backendstartapi.dto.SeedlotFormExtractionDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormInterimDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormOrchardDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormOwnershipDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormSubmissionDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormSubmissionDtoClassB;
import ca.bc.gov.backendstartapi.dto.SeedlotOverrideDto;
import ca.bc.gov.backendstartapi.dto.SeedlotValidationError;
import ca.bc.gov.backendstartapi.entity.seedlot.Seedlot;
import ca.bc.gov.backendstartapi.exception.SeedlotSubmissionValidationException;
import ca.bc.gov.backendstartapi.provider.Provider;
import ca.bc.gov.backendstartapi.repository.ConeCollectionMethodRepository;
import ca.bc.gov.backendstartapi.repository.GameticMethodologyRepository;
import ca.bc.gov.backendstartapi.repository.MethodOfPaymentRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotOverrideTypeRepository;
import ca.bc.gov.backendstartapi.util.CollectionAreaLimits;
import ca.bc.gov.backendstartapi.util.GeometryUtil;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.locationtech.jts.geom.Geometry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Server-side validation for seedlot A-class and B-class submission forms. */
@Service
@RequiredArgsConstructor
public class SeedlotFormValidationService {

  private static final String COLLECTION_CONE_METHOD_CODES_FIELD =
      "seedlotFormCollectionDto.coneCollectionMethodCodes";

  private static final String COLLECTION_GEOMETRY_FIELD =
      "seedlotFormCollectionDto.collectionGeometryGeoJson";

  private static final String MARITIME_SPZ = "M";

  @Qualifier("oracleApi")
  private final Provider oracleApiProvider;
  private final OrchardService orchardService;
  private final ForestClientService forestClientService;
  private final GameticMethodologyRepository gameticMethodologyRepository;
  private final ConeCollectionMethodRepository coneCollectionMethodRepository;
  private final MethodOfPaymentRepository methodOfPaymentRepository;
  private final SeedlotOverrideTypeRepository seedlotOverrideTypeRepository;

  /**
   * Validate the whole submission form. Collects ALL errors, then throws once if any exist. Must
   * run before any DB mutation.
   */
  public void validateSeedlotForm(Seedlot seedlot, SeedlotFormSubmissionDto form) {
    SparLog.info("Validating submission form for seedlot {}", seedlot.getId());
    List<SeedlotValidationError> errors = new ArrayList<>();

    validateOrchardStep(seedlot, form, errors);
    validateCollectionStep(form.seedlotFormCollectionDto(), errors);
    validateOwnershipStep(form.seedlotFormOwnershipDtoList(), errors);
    validateInterimStep(form.seedlotFormInterimDto(), errors);
    validateExtractionStep(form.seedlotFormExtractionDto(), errors);

    if (!errors.isEmpty()) {
      SparLog.info("Seedlot {} failed validation with {} error(s)", seedlot.getId(), errors.size());
      throw new SeedlotSubmissionValidationException(errors);
    }
  }

  /**
   * Validate a Class B submission form. Collects all errors, then throws once if any exist. Must
   * run before any DB mutation.
   */
  public void validateBclassSeedlotForm(Seedlot seedlot, SeedlotFormSubmissionDtoClassB form) {
    SparLog.info("Validating B-class submission form for seedlot {}", seedlot.getId());
    List<SeedlotValidationError> errors = new ArrayList<>();

    if (seedlot.getGeneticClass() == null
        || !"B".equals(seedlot.getGeneticClass().getGeneticClassCode())) {
      errors.add(
          new SeedlotValidationError(
              "seedlotNumber", "Seedlot " + seedlot.getId() + " is not a Class B seedlot."));
    }

    validateBclassCollectionStep(seedlot, form, errors);
    validateAouSpzStep(form.aouSpzList(), errors);
    validateOwnershipStep(form.seedlotFormOwnershipDtoList(), errors);
    validateInterimStep(form.seedlotFormInterimDto(), errors);
    validateExtractionStep(form.seedlotFormExtractionDto(), errors);
    validateOverrides(form.overrides(), errors);

    if (!errors.isEmpty()) {
      SparLog.info(
          "B-class seedlot {} failed validation with {} error(s)", seedlot.getId(), errors.size());
      throw new SeedlotSubmissionValidationException(errors);
    }
  }

  /**
   * Each override needs a known type and a comment, and a type may appear only once: a seedlot has
   * at most one override per type. Null means the overrides are left as they are.
   */
  private void validateOverrides(
      List<SeedlotOverrideDto> overrides, List<SeedlotValidationError> errors) {
    if (overrides == null) {
      return;
    }
    Set<String> seen = new HashSet<>();
    for (int i = 0; i < overrides.size(); i++) {
      SeedlotOverrideDto dto = overrides.get(i);
      String field = "overrides[" + i + "]";
      if (dto == null) {
        errors.add(new SeedlotValidationError(field, "Override must not be empty."));
        continue;
      }
      String code = dto.overrideTypeCode() == null ? "" : dto.overrideTypeCode().strip();
      if (code.isEmpty()) {
        errors.add(
            new SeedlotValidationError(
                field + ".overrideTypeCode", "Override type is required."));
      } else if (!seedlotOverrideTypeRepository.existsById(code)) {
        errors.add(
            new SeedlotValidationError(
                field + ".overrideTypeCode", "Invalid override type: " + code));
      } else if (!seen.add(code)) {
        errors.add(
            new SeedlotValidationError(
                field + ".overrideTypeCode",
                "Override type " + code + " can only be given once."));
      }
      String comment = dto.overrideComment();
      if (comment == null || comment.isBlank()) {
        errors.add(
            new SeedlotValidationError(
                field + ".overrideComment", "A comment is required for an override."));
      } else if (comment.strip().length() > 2000) {
        errors.add(
            new SeedlotValidationError(
                field + ".overrideComment",
                "Override comment must be 2000 characters or fewer."));
      }
    }
  }

  private void validateBclassCollectionStep(
      Seedlot seedlot,
      SeedlotFormSubmissionDtoClassB form,
      List<SeedlotValidationError> errors) {

    SeedlotFormCollectionDtoClassB dto = form.seedlotFormCollectionDto();
    if (dto == null) {
      return;
    }
    validateClientLocation(
        dto.collectionClientNumber(),
        dto.collectionLocnCode(),
        "seedlotFormCollectionDto.collectionClientNumber",
        errors);
    requireEndNotBeforeStart(
        dto.collectionStartDate(),
        dto.collectionEndDate(),
        "seedlotFormCollectionDto.collectionEndDate",
        "Collection end date must not be before the start date.",
        errors);
    requirePositive(dto.noOfContainers(), "seedlotFormCollectionDto.noOfContainers", errors);
    requirePositive(dto.volPerContainer(), "seedlotFormCollectionDto.volPerContainer", errors);
    requirePositive(dto.clctnVolume(), "seedlotFormCollectionDto.clctnVolume", errors);

    validateBclassConeCollectionMethods(dto.coneCollectionMethodCodes(), errors);
    validateBclassRequiredCollectionCodes(dto, errors);
    validateBclassBecAndBcSourceRules(seedlot, dto, errors);
    validateBclassCollectionSpz(seedlot, dto, errors);
    if (dto.collectionAreaRadius() != null
        && dto.collectionAreaRadius()
                .compareTo(BigDecimal.valueOf(CollectionAreaLimits.MAX_RADIUS_KM))
            > 0) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormCollectionDto.collectionAreaRadius",
              "The radius cannot be greater than "
                  + (int) CollectionAreaLimits.MAX_RADIUS_KM
                  + " kilometers."));
    }
    validateBclassCollectionGeometry(dto.collectionGeometryGeoJson(), errors);
  }

  /**
   * Check the drawn collection area against the same limits {@link
   * ca.bc.gov.backendstartapi.service.SeedlotCollectionGeometryService} enforces on save, but as
   * collected field errors rather than a bare 400. Without this the geometry is the one part of the
   * form whose rejection the frontend cannot attach to a field.
   */
  private void validateBclassCollectionGeometry(
      String geoJson, List<SeedlotValidationError> errors) {
    if (geoJson == null || geoJson.isBlank()) {
      return;
    }
    Geometry geometry;
    try {
      geometry = GeometryUtil.fromGeoJson(geoJson);
    } catch (IllegalArgumentException e) {
      errors.add(
          new SeedlotValidationError(
              COLLECTION_GEOMETRY_FIELD, "The collection area geometry could not be read."));
      return;
    }
    if (geometry == null) {
      return;
    }
    for (String message : CollectionAreaLimits.violations(geometry, geoJson)) {
      errors.add(new SeedlotValidationError(COLLECTION_GEOMETRY_FIELD, message));
    }
  }

  private void validateBclassConeCollectionMethods(
      List<Integer> codes, List<SeedlotValidationError> errors) {
    if (codes == null || codes.isEmpty()) {
      errors.add(
          new SeedlotValidationError(
              COLLECTION_CONE_METHOD_CODES_FIELD,
              "At least one cone collection method is required."));
      return;
    }
    for (Integer code : codes) {
      if (code == null || !coneCollectionMethodRepository.existsById(code)) {
        errors.add(
            new SeedlotValidationError(
                COLLECTION_CONE_METHOD_CODES_FIELD,
                "Invalid cone collection method code: " + code));
      }
    }
  }

  private void validateBclassRequiredCollectionCodes(
      SeedlotFormCollectionDtoClassB dto, List<SeedlotValidationError> errors) {
    if (dto.captureMethodCode() == null || dto.captureMethodCode().isBlank()) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormCollectionDto.captureMethodCode",
              "Capture method is required."));
    }
    if (dto.numberTreesFromCode() == null || dto.numberTreesFromCode().isBlank()) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormCollectionDto.numberTreesFromCode",
              "Number of trees collected from is required."));
    }
  }

  private void validateBclassBecAndBcSourceRules(
      Seedlot seedlot,
      SeedlotFormCollectionDtoClassB dto,
      List<SeedlotValidationError> errors) {
    if (Boolean.TRUE.equals(seedlot.getSourceInBc()) && dto.orgUnitNo() == null) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormCollectionDto.orgUnitNo",
              "Collection district org unit is required when BC Source is selected."));
    }
    if (!Boolean.TRUE.equals(dto.collectionBgcValidatedInd())) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormCollectionDto.collectionBgcValidatedInd",
              "Collection BEC must be validated before registration."));
    }
  }

  /**
   * The collection SPZ (where the cones were picked) drives the AOU transfer-limit lookup, so a
   * BC-source lot must have one, and the maritime zone must also carry its geographic area.
   */
  private void validateBclassCollectionSpz(
      Seedlot seedlot,
      SeedlotFormCollectionDtoClassB dto,
      List<SeedlotValidationError> errors) {
    String spz = dto.seedPlanZoneCode();
    boolean hasSpz = spz != null && !spz.isBlank();
    if (Boolean.TRUE.equals(seedlot.getSourceInBc()) && !hasSpz) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormCollectionDto.seedPlanZoneCode",
              "Seed planning zone of the collection area is required when BC Source is"
                  + " selected."));
    }
    if (hasSpz && !spz.equals(seedlot.getSeedPlanZoneCode())) {
      validateBclassSpzForSpecies(seedlot.getVegetationCode(), spz, errors);
    }
    if (hasSpz
        && MARITIME_SPZ.equals(spz)
        && (dto.seedCoastAreaCode() == null || dto.seedCoastAreaCode().isBlank())) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormCollectionDto.seedCoastAreaCode",
              "Geographic area is required when the seed planning zone is M."));
    }
  }

  /**
   * A newly chosen zone must be a current class B zone for the species. The zone already saved on
   * the seedlot is exempt so a lot whose zone has since expired can still be resubmitted.
   */
  private void validateBclassSpzForSpecies(
      String vegCode, String spz, List<SeedlotValidationError> errors) {
    if (vegCode == null) {
      return;
    }
    boolean isValidForSpecies =
        oracleApiProvider.getSpzListByVegCode(vegCode, "B").stream()
            .anyMatch(validSpz -> spz.equals(validSpz.getCode()));
    if (!isValidForSpecies) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormCollectionDto.seedPlanZoneCode",
              "Seed planning zone " + spz + " is not valid for species " + vegCode + "."));
    }
  }

  private void validateAouSpzStep(
      List<SeedPlanZoneDto> spzList, List<SeedlotValidationError> errors) {
    if (spzList == null || spzList.isEmpty()) {
      return;
    }
    if (spzList.size() > 8) {
      errors.add(
          new SeedlotValidationError("aouSpzList", "At most 8 area-of-use SPZ slots are allowed."));
    }
    Set<String> seenCodes = new HashSet<>();
    for (int i = 0; i < spzList.size(); i++) {
      SeedPlanZoneDto spz = spzList.get(i);
      if (spz == null || spz.getCode() == null || spz.getCode().isBlank()) {
        continue;
      }
      if (spz.isPrimary()) {
        errors.add(
            new SeedlotValidationError(
                "aouSpzList[" + i + "].isPrimary",
                "Class B seedlots do not use a primary SPZ slot."));
      }
      if (!seenCodes.add(spz.getCode())) {
        errors.add(
            new SeedlotValidationError(
                "aouSpzList[" + i + "].code",
                "Duplicate area-of-use SPZ code: " + spz.getCode()));
      }
    }
  }

  private void validateOrchardStep(
      Seedlot seedlot, SeedlotFormSubmissionDto form, List<SeedlotValidationError> errors) {
    SeedlotFormOrchardDto dto = form.seedlotFormOrchardDto();
    if (dto == null) {
      return; // structural @NotNull already reported by @Valid
    }

    // O1-O3: primary orchard
    validateOrchardId(
        seedlot, dto.primaryOrchardId(), "seedlotFormOrchardDto.primaryOrchardId", errors);

    // O4: secondary orchard (same O1-O3 checks, only when present)
    if (dto.secondaryOrchardId() != null && !dto.secondaryOrchardId().isBlank()) {
      validateOrchardId(
          seedlot,
          dto.secondaryOrchardId(),
          "seedlotFormOrchardDto.secondaryOrchardId",
          errors);
    }

    // O5: female gametic method code must exist
    if (dto.femaleGameticMthdCode() != null
        && !gameticMethodologyRepository.existsById(dto.femaleGameticMthdCode())) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormOrchardDto.femaleGameticMthdCode",
              "Female gametic method code "
                  + dto.femaleGameticMthdCode()
                  + " is not a valid gametic methodology code."));
    }

    // O5: male gametic method code must exist
    if (dto.maleGameticMthdCode() != null
        && !gameticMethodologyRepository.existsById(dto.maleGameticMthdCode())) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormOrchardDto.maleGameticMthdCode",
              "Male gametic method code "
                  + dto.maleGameticMthdCode()
                  + " is not a valid gametic methodology code."));
    }

    // Note: pollenContaminationMthdCode has no lookup table (no FK; values like "RPM");
    // validation deferred — see #716 spec open questions.

    // O7: if pollenContaminationInd is true, pollenContaminationPct must be non-null and 0..100
    if (Boolean.TRUE.equals(dto.pollenContaminationInd())) {
      Integer pct = dto.pollenContaminationPct();
      if (pct == null || pct < 0 || pct > 100) {
        errors.add(
            new SeedlotValidationError(
                "seedlotFormOrchardDto.pollenContaminationPct",
                "Pollen contamination percentage must be between 0 and 100 when pollen"
                    + " contamination is indicated."));
      }
    }
  }

  private void validateOrchardId(
      Seedlot seedlot, String orchardId, String fieldId, List<SeedlotValidationError> errors) {
    if (orchardId == null || orchardId.isBlank()) {
      return;
    }
    Optional<OrchardDto> orchardOpt = oracleApiProvider.findOrchardById(orchardId);
    if (orchardOpt.isEmpty()) {
      errors.add(new SeedlotValidationError(fieldId, "Orchard " + orchardId + " does not exist."));
      return;
    }
    // O2 (HEADLINE): verify the orchard's species matches the seedlot's species
    String orchardVeg = orchardOpt.get().getVegetationCode();
    if (seedlot.getVegetationCode() != null
        && orchardVeg != null
        && !seedlot.getVegetationCode().equals(orchardVeg)) {
      errors.add(
          new SeedlotValidationError(
              fieldId,
              "Orchard "
                  + orchardId
                  + " (species "
                  + orchardVeg
                  + ") does not belong to the seedlot species "
                  + seedlot.getVegetationCode()
                  + "."));
    }
    // O3: orchard must be active (has an active SPU)
    if (orchardService.findSpuIdByOrchard(orchardId).isEmpty()) {
      errors.add(
          new SeedlotValidationError(fieldId, "Orchard " + orchardId + " is not active."));
    }
  }

  private void validateCollectionStep(
      SeedlotFormCollectionDto dto, List<SeedlotValidationError> errors) {
    if (dto == null) {
      return;
    }
    // C1: verify collection client + location exist in Forest Client API
    validateClientLocation(
        dto.collectionClientNumber(),
        dto.collectionLocnCode(),
        "seedlotFormCollectionDto.collectionClientNumber",
        errors);
    // C2: each cone collection method code must exist in the reference table
    if (dto.coneCollectionMethodCodes() != null) {
      for (Integer code : dto.coneCollectionMethodCodes()) {
        if (code == null || !coneCollectionMethodRepository.existsById(code)) {
          errors.add(
              new SeedlotValidationError(
                  COLLECTION_CONE_METHOD_CODES_FIELD,
                  "Invalid cone collection method code: " + code));
        }
      }
    }
    // C3: end date must not precede start date
    requireEndNotBeforeStart(
        dto.collectionStartDate(),
        dto.collectionEndDate(),
        "seedlotFormCollectionDto.collectionEndDate",
        "Collection end date must not be before the start date.",
        errors);
    // C4: quantity fields must be positive
    requirePositive(
        dto.noOfContainers(), "seedlotFormCollectionDto.noOfContainers", errors);
    requirePositive(
        dto.volPerContainer(), "seedlotFormCollectionDto.volPerContainer", errors);
    requirePositive(
        dto.clctnVolume(), "seedlotFormCollectionDto.clctnVolume", errors);
  }

  /**
   * Validates that a forest client + location pair exists. Only a 404 (NOT_FOUND) response from the
   * upstream forest-client API is treated as a user validation error ("does not exist"). ALL other
   * outcomes propagate unchanged: other 4xx responses (e.g. 400/401/403/409, which indicate a SPAR
   * programming or configuration error), 5xx responses, and raw network failures (e.g.
   * ResourceAccessException, which is not a ResponseStatusException and is therefore not caught
   * here).
   */
  private void validateClientLocation(
      String clientNumber,
      String locationCode,
      String fieldId,
      List<SeedlotValidationError> errors) {
    if (clientNumber == null || locationCode == null) {
      return; // structural check handled by @Valid
    }
    try {
      forestClientService.fetchSingleClientLocation(clientNumber, locationCode);
    } catch (ResponseStatusException e) {
      if (e.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
        errors.add(
            new SeedlotValidationError(
                fieldId,
                "Client " + clientNumber + " / location " + locationCode + " does not exist."));
      } else {
        throw e;
      }
    }
  }

  private void requirePositive(
      BigDecimal value, String fieldId, List<SeedlotValidationError> errors) {
    if (value != null && value.signum() <= 0) {
      errors.add(new SeedlotValidationError(fieldId, "Value must be greater than zero."));
    }
  }

  private BigDecimal nz(BigDecimal v) {
    return v == null ? BigDecimal.ZERO : v;
  }

  private void requireEndNotBeforeStart(
      LocalDate start,
      LocalDate end,
      String fieldId,
      String message,
      List<SeedlotValidationError> errors) {
    if (start != null && end != null && end.isBefore(start)) {
      errors.add(new SeedlotValidationError(fieldId, message));
    }
  }

  private void validateOwnershipStep(
      List<SeedlotFormOwnershipDto> owners, List<SeedlotValidationError> errors) {
    if (owners == null) {
      owners = List.of();
    }

    BigDecimal totalOwned = BigDecimal.ZERO;
    Set<String> seenPairs = new HashSet<>();

    for (int i = 0; i < owners.size(); i++) {
      SeedlotFormOwnershipDto o = owners.get(i);
      String base = "seedlotFormOwnershipDtoList[" + i + "]";

      // OW1: client/location must exist in Forest Client API
      validateClientLocation(
          o.ownerClientNumber(), o.ownerLocnCode(), base + ".ownerClientNumber", errors);

      // OW2: method of payment code must exist in reference table
      if (o.methodOfPaymentCode() != null
          && !methodOfPaymentRepository.existsById(o.methodOfPaymentCode())) {
        errors.add(
            new SeedlotValidationError(
                base + ".methodOfPaymentCode",
                "Invalid method of payment code: " + o.methodOfPaymentCode()));
      }

      if (o.sparFundSrceCode() == null || o.sparFundSrceCode().isBlank()) {
        errors.add(
            new SeedlotValidationError(
                base + ".sparFundSrceCode", "Funding source is required."));
      }

      // OW5: duplicate owner client+location pair
      if (o.ownerClientNumber() != null && o.ownerLocnCode() != null) {
        String key = o.ownerClientNumber() + "|" + o.ownerLocnCode();
        if (!seenPairs.add(key)) {
          errors.add(
              new SeedlotValidationError(
                  base + ".ownerClientNumber", "Duplicate owner client/location: " + key));
        }
      }

      // OW4: reserved + surplus must not exceed owned
      BigDecimal owned = nz(o.originalPctOwned());
      BigDecimal rsrvd = nz(o.originalPctRsrvd());
      BigDecimal srpls = nz(o.originalPctSrpls());
      BigDecimal reservedSurplusTotal = rsrvd.add(srpls);
      if (reservedSurplusTotal.compareTo(new BigDecimal("100")) > 0) {
        errors.add(
            new SeedlotValidationError(
                base + ".originalPctRsrvd",
                "Reserved + surplus percentage must equal 100, was " + reservedSurplusTotal + "."));
      }
      totalOwned = totalOwned.add(owned);
    }

    // OW3: sum of all owned percentages must equal 100
    if (totalOwned.compareTo(new BigDecimal("100")) != 0) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormOwnershipDtoList",
              "Total owned percentage across owners must equal 100, was " + totalOwned + "."));
    }
  }

  private void validateInterimStep(
      SeedlotFormInterimDto dto, List<SeedlotValidationError> errors) {
    if (dto == null) {
      return;
    }
    // I1: verify interim storage client + location exist in Forest Client API
    validateClientLocation(
        dto.intermStrgClientNumber(),
        dto.intermStrgLocnCode(),
        "seedlotFormInterimDto.intermStrgClientNumber",
        errors);
    // I2 (partial): OTH facility type requires a description.
    // Full facility-code validation (checking intermFacilityCode against a lookup table) is
    // intentionally deferred — no intermFacilityCode reference table exists in the database
    // yet (#716).
    if ("OTH".equals(dto.intermFacilityCode())
        && (dto.intermOtherFacilityDesc() == null || dto.intermOtherFacilityDesc().isBlank())) {
      errors.add(
          new SeedlotValidationError(
              "seedlotFormInterimDto.intermOtherFacilityDesc",
              "A storage facility description is required when the facility type is 'Other'."));
    }
    // I3: end date must not precede start date
    requireEndNotBeforeStart(
        dto.intermStrgStDate(),
        dto.intermStrgEndDate(),
        "seedlotFormInterimDto.intermStrgEndDate",
        "Interim storage end date must not be before the start date.",
        errors);
  }

  private void validateExtractionStep(
      SeedlotFormExtractionDto dto, List<SeedlotValidationError> errors) {
    if (dto == null) {
      return;
    }
    // E1: verify extractory client + location exist in Forest Client API
    validateClientLocation(
        dto.extractoryClientNumber(),
        dto.extractoryLocnCode(),
        "seedlotFormExtractionDto.extractoryClientNumber",
        errors);
    // E2: verify storage client + location exist in Forest Client API
    validateClientLocation(
        dto.storageClientNumber(),
        dto.storageLocnCode(),
        "seedlotFormExtractionDto.storageClientNumber",
        errors);
    // E3a: extraction dates
    requireEndNotBeforeStart(
        dto.extractionStDate(),
        dto.extractionEndDate(),
        "seedlotFormExtractionDto.extractionEndDate",
        "Extraction end date must not be before the start date.",
        errors);
    // E3b: temporary storage dates
    requireEndNotBeforeStart(
        dto.temporaryStrgStartDate(),
        dto.temporaryStrgEndDate(),
        "seedlotFormExtractionDto.temporaryStrgEndDate",
        "Temporary storage end date must not be before the start date.",
        errors);
  }
}
