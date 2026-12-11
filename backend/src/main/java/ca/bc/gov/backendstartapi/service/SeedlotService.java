package ca.bc.gov.backendstartapi.service;

import ca.bc.gov.backendstartapi.config.Constants;
import ca.bc.gov.backendstartapi.config.FeatureFlagConfig;
import ca.bc.gov.backendstartapi.config.SparLog;
import ca.bc.gov.backendstartapi.dto.GeneticWorthTraitsDto;
import ca.bc.gov.backendstartapi.dto.GeospatialRequestDto;
import ca.bc.gov.backendstartapi.dto.GeospatialRespondDto;
import ca.bc.gov.backendstartapi.dto.OrchardDto;
import ca.bc.gov.backendstartapi.dto.OrchardParentTreeValsDto;
import ca.bc.gov.backendstartapi.dto.ParentTreeGeneticQualityDto;
import ca.bc.gov.backendstartapi.dto.PtCalculationResDto;
import ca.bc.gov.backendstartapi.dto.PtValsCalReqDto;
import ca.bc.gov.backendstartapi.dto.SeedPlanZoneDto;
import ca.bc.gov.backendstartapi.dto.SeedlotAclassFormDto;
import ca.bc.gov.backendstartapi.dto.SeedlotApplicationPatchDto;
import ca.bc.gov.backendstartapi.dto.SeedlotBclassDetailDto;
import ca.bc.gov.backendstartapi.dto.SeedlotBclassFormDto;
import ca.bc.gov.backendstartapi.dto.SeedlotCollectionGeometryDto;
import ca.bc.gov.backendstartapi.dto.SeedlotCreateDto;
import ca.bc.gov.backendstartapi.dto.SeedlotDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormCollectionDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormCollectionDtoClassB;
import ca.bc.gov.backendstartapi.dto.SeedlotFormExtractionDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormInterimDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormOrchardDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormOwnershipDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormParentTreeSmpDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormSmpParentOutsideDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormSubmissionDto;
import ca.bc.gov.backendstartapi.dto.SeedlotFormSubmissionDtoClassB;
import ca.bc.gov.backendstartapi.dto.SeedlotManagementBreedingValueDto;
import ca.bc.gov.backendstartapi.dto.SeedlotOverrideDto;
import ca.bc.gov.backendstartapi.dto.SeedlotSaveInMemoryDto;
import ca.bc.gov.backendstartapi.dto.SeedlotStatusResponseDto;
import ca.bc.gov.backendstartapi.dto.oracle.AreaOfUseDto;
import ca.bc.gov.backendstartapi.dto.oracle.SpuDto;
import ca.bc.gov.backendstartapi.dto.oracle.SuperiorProvenanceDto;
import ca.bc.gov.backendstartapi.entity.ActiveOrchardSpuEntity;
import ca.bc.gov.backendstartapi.entity.GeneticClassEntity;
import ca.bc.gov.backendstartapi.entity.SeedlotGeneticWorth;
import ca.bc.gov.backendstartapi.entity.SeedlotParentTree;
import ca.bc.gov.backendstartapi.entity.SeedlotParentTreeGeneticQuality;
import ca.bc.gov.backendstartapi.entity.SeedlotParentTreeSmpMix;
import ca.bc.gov.backendstartapi.entity.SeedlotSeedPlanZoneEntity;
import ca.bc.gov.backendstartapi.entity.SeedlotSourceEntity;
import ca.bc.gov.backendstartapi.entity.SeedlotStatusEntity;
import ca.bc.gov.backendstartapi.entity.SmpMix;
import ca.bc.gov.backendstartapi.entity.SmpMixGeneticQuality;
import ca.bc.gov.backendstartapi.entity.embeddable.AuditInformation;
import ca.bc.gov.backendstartapi.entity.idclass.SeedlotParentTreeId;
import ca.bc.gov.backendstartapi.entity.seedlot.Seedlot;
import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotCollectionGeometry;
import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotOrchard;
import ca.bc.gov.backendstartapi.exception.FeatureDisabledException;
import ca.bc.gov.backendstartapi.exception.GeneticClassNotFoundException;
import ca.bc.gov.backendstartapi.exception.InvalidSeedlotRequestException;
import ca.bc.gov.backendstartapi.exception.NoSpuForOrchardException;
import ca.bc.gov.backendstartapi.exception.OracleApiProviderException;
import ca.bc.gov.backendstartapi.exception.PtGeoDataNotFoundException;
import ca.bc.gov.backendstartapi.exception.SeedlotConflictDataException;
import ca.bc.gov.backendstartapi.exception.SeedlotFormValidationException;
import ca.bc.gov.backendstartapi.exception.SeedlotNotFoundException;
import ca.bc.gov.backendstartapi.exception.SeedlotSourceNotFoundException;
import ca.bc.gov.backendstartapi.exception.SeedlotStatusNotFoundException;
import ca.bc.gov.backendstartapi.mapper.SeedlotFormCollectionBclassMapper;
import ca.bc.gov.backendstartapi.mapper.SeedlotFormStepMapper;
import ca.bc.gov.backendstartapi.provider.Provider;
import ca.bc.gov.backendstartapi.repository.GeneticClassRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotCollectionGeometryRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotSeedPlanZoneRepository;
import ca.bc.gov.backendstartapi.repository.SeedlotSourceRepository;
import ca.bc.gov.backendstartapi.security.LoggedUserService;
import ca.bc.gov.backendstartapi.security.UserInfo;
import ca.bc.gov.backendstartapi.util.GeometryUtil;
import ca.bc.gov.backendstartapi.util.SeedlotMeanGeoCalculator;
import ca.bc.gov.backendstartapi.util.ValueUtil;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** This class contains methods for handling Seedlots in the database. */
@RequiredArgsConstructor
@Service
public class SeedlotService {

  private final SeedlotRepository seedlotRepository;

  private final SeedlotSourceRepository seedlotSourceRepository;

  private final GeneticClassRepository geneticClassRepository;

  private final LoggedUserService loggedUserService;

  private final SeedlotCollectionMethodService seedlotCollectionMethodService;

  private final SeedlotOwnerQuantityService seedlotOwnerQuantityService;

  private final SeedlotOrchardService seedlotOrchardService;

  private final SeedlotParentTreeService seedlotParentTreeService;

  private final SeedlotParentTreeGeneticQualityService seedlotParentTreeGeneticQualityService;

  private final SeedlotGeneticWorthService seedlotGeneticWorthService;

  private final SmpMixService smpMixService;

  private final SmpMixGeneticQualityService smpMixGeneticQualityService;

  private final SeedlotParentTreeSmpMixService seedlotParentTreeSmpMixService;

  private final SeedlotStatusService seedlotStatusService;

  private final OrchardService orchardService;

  private final SeedlotSeedPlanZoneRepository seedlotSeedPlanZoneRepository;

  private final ParentTreeService parentTreeService;

  private final TscAdminService tscAdminService;

  @Qualifier("oracleApi")
  private final Provider oracleApiProvider;

  private final SeedlotFormValidationService seedlotFormValidationService;

  private final SeedlotCollectionGeometryRepository seedlotCollectionGeometryRepository;

  private final SeedlotCollectionGeometryService seedlotCollectionGeometryService;

  private final SeedlotFormCollectionBclassMapper seedlotFormCollectionBclassMapper;

  private final SeedlotFormStepMapper seedlotFormStepMapper;

  private final SaveSeedlotFormService saveSeedlotFormService;

  private final FeatureFlagConfig featureFlagConfig;

  private final BclassAreaOfUseService bclassAreaOfUseService;

  private final SeedlotOverrideService seedlotOverrideService;

  /**
   * Creates a Seedlot in the database.
   *
   * @param createDto A {@link SeedlotCreateDto} with required fields to create a seedlot.
   * @return A {@link SeedlotStatusResponseDto} containing the number and the status of the created
   *     seedlot.
   */
  @Transactional
  public SeedlotStatusResponseDto createSeedlot(SeedlotCreateDto createDto) {
    SparLog.info("Create Seedlot started.");

    // This endpoint serves both classes, so the toggle can't be enforced by the
    // @RequiresSeedlotB interceptor; the class is only known from the payload.
    if (Character.valueOf('B').equals(createDto.geneticClassCode())
        && !featureFlagConfig.isSeedlotBclassEnabled()) {
      throw new FeatureDisabledException(FeatureFlagConfig.SEEDLOT_B_DISABLED_MESSAGE);
    }

    Seedlot seedlot = new Seedlot(nextSeedlotNumber(createDto.geneticClassCode()));

    // Newly created seedlot has a status of INCOMPLETE, will change to PENDING once a row is
    // created in the table seedlot_registration_a_class_save
    Optional<SeedlotStatusEntity> seedLotStatusEntity =
        seedlotStatusService.findById(Constants.INCOMPLETE_SEEDLOT_STATUS);
    seedlot.setSeedlotStatus(seedLotStatusEntity.orElseThrow(SeedlotStatusNotFoundException::new));

    seedlot.setApplicantClientNumber(createDto.applicantClientNumber());
    seedlot.setApplicantLocationCode(createDto.applicantLocationCode());
    seedlot.setApplicantEmailAddress(createDto.applicantEmailAddress());
    seedlot.setVegetationCode(createDto.vegetationCode());

    Optional<GeneticClassEntity> classEntity =
        geneticClassRepository.findById(createDto.geneticClassCode().toString());
    seedlot.setGeneticClass(classEntity.orElseThrow(GeneticClassNotFoundException::new));

    applySeedlotSource(seedlot, createDto.seedlotSourceCode());

    seedlot.setIntendedForCrownLand(createDto.toBeRegistrdInd());
    seedlot.setSourceInBc(createDto.bcSourceInd());
    seedlot.setAuditInformation(new AuditInformation(loggedUserService.getLoggedUserId()));

    SparLog.debug("Seedlot to insert: {}", seedlot);

    seedlotRepository.save(seedlot);

    SparLog.info("New seedlot saved with success!");

    return new SeedlotStatusResponseDto(
        seedlot.getId(), seedlot.getSeedlotStatus().getSeedlotStatusCode());
  }

  /**
   * Retrieved the next Seedlot number according to genetic class.
   *
   * @return A String containing the next number.
   * @throws InvalidSeedlotRequestException in case of errors.
   */
  private String nextSeedlotNumber(Character seedlotClassCode) {
    SparLog.info("Retrieving next seedlot number for class-{}", seedlotClassCode);

    Integer min;
    Integer max;
    if (seedlotClassCode.equals('B')) {
      min = Constants.CLASS_B_SEEDLOT_NUM_MIN;
      max = Constants.CLASS_B_SEEDLOT_NUM_MAX;
    } else {
      min = Constants.CLASS_A_SEEDLOT_NUM_MIN;
      max = Constants.CLASS_A_SEEDLOT_NUM_MAX;
    }

    Integer seedlotNumber = seedlotRepository.findNextSeedlotNumber(min, max);

    if (!ValueUtil.hasValue(seedlotNumber)) {
      seedlotNumber = min;
    } else {
      seedlotNumber += 1;
    }

    if (seedlotNumber > max) {
      SparLog.error(
          "Class-{} seedlot number band exhausted (max {} reached)", seedlotClassCode, max);
      throw new InvalidSeedlotRequestException();
    }

    SparLog.info("Next seedlot number for class-{} {}", seedlotClassCode, seedlotNumber);
    return String.valueOf(seedlotNumber);
  }

  /**
   * Retrieve a paginated list of seedlot for the user selected client.
   *
   * @param clientId the id of the client to fetch the seedlots for
   * @param pageNumber the page number for the paginated search
   * @param pageSize the size of the page
   * @return a list of the user's seedlots
   */
  public Optional<Page<Seedlot>> getSeedlotByClientId(
      String clientId, int pageNumber, int pageSize) {
    Optional<UserInfo> userInfo = loggedUserService.getLoggedUserInfo();

    loggedUserService.verifySeedlotAccessPrivilege(clientId);

    SparLog.info(
        "Retrieving paginated list of seedlots for the user: {} with client id: {}",
        userInfo.isPresent() ? userInfo.get().id() : null,
        clientId);

    if (pageSize == 0) {
      SparLog.info("No given value for the page size, using default 10.");
      pageSize = 10;
    }

    SparLog.info("Pagination settings: pageNumber {}, pageSize {}", pageNumber, pageSize);
    Pageable sortedPageable =
        PageRequest.of(
            pageNumber, pageSize, Sort.by(Direction.DESC, "AuditInformation_UpdateTimestamp"));

    Page<Seedlot> seedlotPage =
        seedlotRepository.findAllByApplicantClientNumber(clientId, sortedPageable);
    SparLog.info("{} results and {} pages", seedlotPage.getNumber(), seedlotPage.getTotalPages());
    return Optional.of(seedlotPage);
  }

  /**
   * Retrieve a single seedlot information.
   *
   * @param seedlotNumber the seedlot number of the seedlot to fetch the information
   * @return A {@link SeedlotDto}.
   * @throws SeedlotNotFoundException in case of errors.
   */
  public SeedlotDto getSingleSeedlotInfo(@NonNull String seedlotNumber) {

    SparLog.info("Retrieving information for Seedlot number {}", seedlotNumber);

    Seedlot seedlotEntity =
        seedlotRepository.findById(seedlotNumber).orElseThrow(SeedlotNotFoundException::new);

    SparLog.info("Seedlot number {} found", seedlotNumber);

    loggedUserService.verifySeedlotAccessPrivilege(seedlotEntity.getApplicantClientNumber());

    SeedlotDto seedlotDto = new SeedlotDto();
    seedlotDto.setSeedlot(seedlotEntity);

    if (isBclassSeedlot(seedlotEntity)) {
      fillBclassSeedlotDetail(seedlotDto);
    } else {
      fillAclassSeedlotDetail(seedlotDto);
    }

    seedlotDto.setCalculatedValues(loadGeneticWorthTraits(seedlotNumber));

    return seedlotDto;
  }

  private boolean isBclassSeedlot(Seedlot seedlot) {
    return seedlot.getGeneticClass() != null
        && "B".equals(seedlot.getGeneticClass().getGeneticClassCode());
  }

  /**
   * Sets the seedlot source, which qualifies the parent trees of an orchard and therefore only
   * applies to class A. Class B seedlots are naturally collected and are left without a source,
   * while class A seedlots must always have one.
   *
   * @param seedlot The seedlot being created or updated, with its genetic class already set
   * @param seedlotSourceCode The requested source code, or null for a class B seedlot
   */
  private void applySeedlotSource(Seedlot seedlot, String seedlotSourceCode) {
    if (ValueUtil.hasValue(seedlotSourceCode)) {
      SeedlotSourceEntity seedlotSource =
          seedlotSourceRepository
              .findById(seedlotSourceCode)
              .orElseThrow(SeedlotSourceNotFoundException::new);

      seedlot.setSeedlotSource(seedlotSource);
    } else if (!isBclassSeedlot(seedlot)) {
      SparLog.info("Missing seedlot source code for class A seedlot {}", seedlot.getId());
      throw new InvalidSeedlotRequestException();
    }
  }

  private void fillAclassSeedlotDetail(SeedlotDto seedlotDto) {
    String seedlotNumber = seedlotDto.getSeedlot().getId();
    fillPrimarySpu(seedlotDto);

    SparLog.info("Finding associated seedlot SPZs for seedlot {}", seedlotNumber);

    List<SeedlotSeedPlanZoneEntity> spzList =
        seedlotSeedPlanZoneRepository.findAllBySeedlot_id(seedlotNumber);

    SparLog.info("Found {} SPZs for seedlot {}", spzList.size(), seedlotNumber);

    SeedPlanZoneDto primarySpz = null;
    List<SeedPlanZoneDto> additionalSpzList = new ArrayList<>();

    if (!spzList.isEmpty()) {
      List<SeedlotSeedPlanZoneEntity> primarySpzList =
          spzList.stream().filter(SeedlotSeedPlanZoneEntity::getIsPrimary).toList();

      if (!primarySpzList.isEmpty()) {
        SeedlotSeedPlanZoneEntity primarySpzEntity = primarySpzList.get(0);
        primarySpz =
            new SeedPlanZoneDto(
                primarySpzEntity.getSpzCode(),
                primarySpzEntity.getSpzDescription(),
                primarySpzEntity.getIsPrimary());
      }

      additionalSpzList =
          spzList.stream()
              .filter(spz -> !spz.getIsPrimary())
              .map(
                  spz ->
                      new SeedPlanZoneDto(
                          spz.getSpzCode(), spz.getSpzDescription(), spz.getIsPrimary()))
              .toList();
    }

    seedlotDto.setPrimarySpz(primarySpz);
    seedlotDto.setAdditionalSpzList(additionalSpzList);
  }

  private void fillBclassSeedlotDetail(SeedlotDto seedlotDto) {
    Seedlot seedlot = seedlotDto.getSeedlot();
    String seedlotNumber = seedlot.getId();

    List<SeedPlanZoneDto> aouSpzList = loadBclassAouSpzList(seedlotNumber);
    SeedlotCollectionGeometryDto collectionGeometry = loadCollectionGeometryOrNull(seedlotNumber);

    seedlotDto.setBclassDetail(
        new SeedlotBclassDetailDto(
            aouSpzList,
            collectionGeometry,
            seedlot.getProvenanceId(),
            findProvenanceDescription(seedlot)));
  }

  /**
   * Display name of a migrated B+ seedlot's provenance. This only labels a read-only field, so a
   * missing provenance or a failed lookup leaves it null (the screen then shows the id) instead of
   * failing the whole seedlot view.
   */
  private String findProvenanceDescription(Seedlot seedlot) {
    Integer provenanceId = seedlot.getProvenanceId();
    if (provenanceId == null) {
      return null;
    }
    try {
      Optional<String> description =
          oracleApiProvider
              .getSuperiorProvenance(provenanceId)
              .map(SuperiorProvenanceDto::provenanceDescription);
      if (description.isEmpty()) {
        SparLog.warn(
            "Superior provenance {} of seedlot {} not found in oracle-api",
            provenanceId,
            seedlot.getId());
      }
      return description.orElse(null);
    } catch (ResponseStatusException e) {
      // oracle-api errors, including OracleApiProviderException for 5xx and connection failures
      SparLog.warn(
          "Superior provenance {} lookup failed for seedlot {}: {}",
          provenanceId,
          seedlot.getId(),
          e.getMessage());
      return null;
    }
  }

  private List<SeedPlanZoneDto> loadBclassAouSpzList(String seedlotNumber) {
    return seedlotSeedPlanZoneRepository.findAllBySeedlot_id(seedlotNumber).stream()
        .map(
            spz ->
                new SeedPlanZoneDto(
                    spz.getSpzCode(), spz.getSpzDescription(), spz.getIsPrimary()))
        .toList();
  }

  private List<SeedlotFormOwnershipDto> loadOwnershipStep(String seedlotNumber) {
    return seedlotOwnerQuantityService.findAllBySeedlot(seedlotNumber).stream()
        .filter(
            owner ->
                owner.getOriginalPercentageOwned() != null
                    && owner.getOriginalPercentageOwned().compareTo(BigDecimal.ZERO) > 0)
        .map(seedlotFormStepMapper::toOwnershipDto)
        .toList();
  }

  private SeedlotCollectionGeometryDto loadCollectionGeometryOrNull(String seedlotNumber) {
    return seedlotCollectionGeometryRepository
        .findBySeedlotNumber(seedlotNumber)
        .map(this::toCollectionGeometryDto)
        .orElse(null);
  }

  private SeedlotCollectionGeometryDto toCollectionGeometryDto(SeedlotCollectionGeometry geometry) {
    return new SeedlotCollectionGeometryDto(
        geometry.getSeedlotNumber(),
        GeometryUtil.toGeoJson(geometry.getGeometry()),
        geometry.getFeatureClassSkey(),
        geometry.getFeatureArea(),
        geometry.getFeaturePerimeter(),
        geometry.getObservationDate(),
        geometry.getRevisionCount());
  }

  private List<GeneticWorthTraitsDto> loadGeneticWorthTraits(String seedlotNumber) {
    SparLog.info("Finding Seedlot genetic worth for seedlot number {}", seedlotNumber);
    List<SeedlotGeneticWorth> genWorthData =
        seedlotGeneticWorthService.getAllBySeedlotNumber(seedlotNumber);

    List<GeneticWorthTraitsDto> genWorthTraits = new ArrayList<>();
    genWorthData.forEach(
        genWorth -> {
          GeneticWorthTraitsDto dto =
              new GeneticWorthTraitsDto(
                  genWorth.getGeneticWorthCode(),
                  null,
                  genWorth.getGeneticQualityValue(),
                  genWorth.getTestedParentTreeContributionPercentage());
          genWorthTraits.add(dto);
        });
    SparLog.info(
        "Found {} Seedlot genetic worth stored for seedlot number {}",
        genWorthTraits.size(),
        seedlotNumber);
    return genWorthTraits;
  }

  /**
   * Find spu data from oracle and set it in the dto.
   *
   * @param seedlotDto the dto to set data in.
   */
  private void fillPrimarySpu(SeedlotDto seedlotDto) {
    Seedlot seedlot = seedlotDto.getSeedlot();
    String seedlotNumber = seedlot.getId();

    SparLog.info("Finding primary SPU data for seedlot {}", seedlotNumber);

    Optional<SeedlotOrchard> optionalSeedlotOrchard =
        seedlotOrchardService.getPrimarySeedlotOrchard(seedlotNumber);

    // Do nothing if this seedlot does not have a primary orchard
    if (optionalSeedlotOrchard.isEmpty()) {
      SparLog.info("No seedlot primary orchard found for seedlot: {}", seedlotNumber);
      return;
    }

    String orchardId = optionalSeedlotOrchard.get().getOrchardId();

    SparLog.info("Seedlot {} has primary orchard {}", seedlotNumber, orchardId);

    // Find the active SPU id associated with this seedlot orchard
    Optional<ActiveOrchardSpuEntity> optActiveSpu = orchardService.findSpuIdByOrchard(orchardId);

    if (optActiveSpu.isEmpty()) {
      SparLog.info("No active spu found for orchard id: {}", orchardId);
      return;
    }

    Integer spuId = optActiveSpu.get().getSeedPlanningUnitId();

    Optional<SpuDto> optSpuDto = oracleApiProvider.getSpuById(spuId);

    if (optSpuDto.isEmpty()) {
      SparLog.info("Cannot find SpuDto from Oracle for spu ", spuId);
      return;
    }

    seedlotDto.setPrimarySpu(optSpuDto.get());
  }

  /**
   * Auxiliar function to get the genetic quality for each seedlot's parent tree.
   *
   * @param parentTreeId the parent tree id to get the genetic quality
   * @param seedlotNumber the seedlot that the current parent tree is
   * @return a list of {@link ParentTreeGeneticQualityDto}
   */
  private List<ParentTreeGeneticQualityDto> getParentTreeGenQual(
      Integer parentTreeId, String seedlotNumber) {
    List<SeedlotParentTreeGeneticQuality> genQualityData =
        seedlotParentTreeGeneticQualityService.getAllBySeedlotNumber(seedlotNumber);

    List<ParentTreeGeneticQualityDto> parentTreeGenQualList = new ArrayList<>();

    for (SeedlotParentTreeGeneticQuality parentTreeGenQual : genQualityData) {
      Integer curParentTreeId = parentTreeGenQual.getId().getSeedlotParentTree().getParentTreeId();
      if (curParentTreeId.equals(parentTreeId)) {
        ParentTreeGeneticQualityDto parentTreeGenQualDto =
            new ParentTreeGeneticQualityDto(
                parentTreeGenQual.getGeneticTypeCode(),
                parentTreeGenQual.getGeneticWorth().getGeneticWorthCode(),
                parentTreeGenQual.getGeneticQualityValue(),
                // We cannot know this for sure, see explanation down below.
                null,
                parentTreeGenQual.getQualityValueEstimated());
        parentTreeGenQualList.add(parentTreeGenQualDto);
      }
    }

    return parentTreeGenQualList;
  }

  /*
   * Explanation for isTested is unknown
   * What we know: untested_ind = True if estimated = True and pt.tested_ind = False
   *
   * - If untestedInd is true and estimatedInd is true:
   *     - testedInd is definitely false.
   * - If untestedInd is false and estimatedInd is true:
   *     - testedInd is definitely true.
   * - If estimatedInd is false:
   *     - The value of testedInd cannot be determined from untestedInd alone.
   */

  /**
   * Auxiliar function to get the genetic quality for each seedlot's SMP Mix parent tree.
   *
   * @param mixTabInfo the Smp mix parent tree information
   * @param seedlotNumber the seedlot that the current parent tree is
   * @param sptMap a map of each parent tree in the orchard, to check if any smp mix parent tree is
   *     in the orchard or not
   * @return a list of {@link ParentTreeGeneticQualityDto}
   */
  private List<ParentTreeGeneticQualityDto> getSmpMixParentTreeGenQual(
      SmpMix mixTabInfo, String seedlotNumber, Map<SeedlotParentTreeId, SeedlotParentTree> sptMap) {
    List<SmpMixGeneticQuality> smpMixGenQualData =
        smpMixGeneticQualityService.getAllBySeedlotNumber(seedlotNumber);

    List<SeedlotParentTreeSmpMix> parentTreeSmpMixData =
        seedlotParentTreeSmpMixService.getAllBySeedlotNumber(seedlotNumber);

    List<ParentTreeGeneticQualityDto> smpMixGenQualList = new ArrayList<>();

    // If the current parent tree is in the orchard and also on the SMP Mix,
    // then, the genetic quality data comes from SeedlotParentTreeSmpMix list,
    // else, the gen quality data comes from SmpMixGeneticQuality
    if (sptMap.containsKey(mixTabInfo.getSeedlotParentTreeId())) {
      for (SeedlotParentTreeSmpMix sptSmpMixGenQual : parentTreeSmpMixData) {
        Integer parentTreeId = sptSmpMixGenQual.getId().getSeedlotParentTree().getParentTreeId();
        if (parentTreeId == mixTabInfo.getParentTreeId()) {
          ParentTreeGeneticQualityDto parentTreeGenQualDto =
              new ParentTreeGeneticQualityDto(
                  sptSmpMixGenQual.getGeneticTypeCode(),
                  sptSmpMixGenQual.getGeneticWorth().getGeneticWorthCode(),
                  sptSmpMixGenQual.getGeneticQualityValue(),
                  null,
                  null);
          smpMixGenQualList.add(parentTreeGenQualDto);
        }
      }
    } else {
      for (SmpMixGeneticQuality smpMixGenQual : smpMixGenQualData) {
        Integer parentTreeId = smpMixGenQual.getId().getSmpMix().getParentTreeId();
        if (parentTreeId.equals(mixTabInfo.getParentTreeId())) {
          ParentTreeGeneticQualityDto parentTreeGenQualDto =
              new ParentTreeGeneticQualityDto(
                  smpMixGenQual.getGeneticTypeCode(),
                  smpMixGenQual.getGeneticWorth().getGeneticWorthCode(),
                  smpMixGenQual.getGeneticQualityValue(),
                  null,
                  null);
          smpMixGenQualList.add(parentTreeGenQualDto);
        }
      }
    }

    return smpMixGenQualList;
  }

  /**
   * Retrieve a single seedlot information, with all parent tree data and calculation results.
   *
   * @param seedlotNumber the seedlot number of the seedlot to fetch the information
   * @return A {@link SeedlotAclassFormDto} containing the number and the status of the created
   *     seedlot.
   * @throws SeedlotNotFoundException in case of errors.
   */
  public SeedlotAclassFormDto getAclassSeedlotFormInfo(@NonNull String seedlotNumber) {
    SparLog.info("Retrieving complete information for A-class Seedlot number {}", seedlotNumber);

    List<SeedlotParentTree> parentTreeData =
        seedlotParentTreeService.getAllSeedlotParentTree(seedlotNumber);

    List<SmpMix> smpMixsData = smpMixService.getAllBySeedlotNumber(seedlotNumber);

    List<SeedlotGeneticWorth> genWorthData =
        seedlotGeneticWorthService.getAllBySeedlotNumber(seedlotNumber);

    List<SeedlotFormParentTreeSmpDto> parentTreesInfo = new ArrayList<>();

    // Iterate thru the seedlot parent tree list and get these
    // seedlot data
    for (SeedlotParentTree parentTree : parentTreeData) {
      SeedlotFormParentTreeSmpDto curParentTree =
          new SeedlotFormParentTreeSmpDto(
              seedlotNumber,
              parentTree.getParentTreeId(),
              parentTree.getParentTreeNumber(),
              parentTree.getConeCount(),
              parentTree.getPollenCount(),
              parentTree.getSmpSuccessPercentage(),
              parentTree.getNonOrchardPollenContaminationCount(),
              null,
              null,
              getParentTreeGenQual(parentTree.getParentTreeId(), seedlotNumber));

      parentTreesInfo.add(curParentTree);
    }

    List<SeedlotFormParentTreeSmpDto> smpMixParentTreesInfo = new ArrayList<>();

    if (smpMixsData.size() > 0) {
      // This map is used to see if any SMPMix parent tree
      // are in the current orchard
      Map<SeedlotParentTreeId, SeedlotParentTree> sptMap =
          parentTreeData.stream()
              .collect(Collectors.toMap(SeedlotParentTree::getId, Function.identity()));

      for (SmpMix mixTabInfo : smpMixsData) {
        SeedlotFormParentTreeSmpDto curSmpMix =
            new SeedlotFormParentTreeSmpDto(
                seedlotNumber,
                mixTabInfo.getParentTreeId(),
                mixTabInfo.getParentTreeNumber(),
                null,
                null,
                null,
                null,
                mixTabInfo.getAmountOfMaterial(),
                mixTabInfo.getProportion(),
                getSmpMixParentTreeGenQual(mixTabInfo, seedlotNumber, sptMap));
        smpMixParentTreesInfo.add(curSmpMix);
      }
    }

    List<GeneticWorthTraitsDto> calculatedGenWorth = new ArrayList<>();

    for (SeedlotGeneticWorth genWorth : genWorthData) {
      GeneticWorthTraitsDto curGenWorth =
          new GeneticWorthTraitsDto(
              genWorth.getGeneticWorthCode(),
              null,
              genWorth.getGeneticQualityValue(),
              genWorth.getTestedParentTreeContributionPercentage());
      calculatedGenWorth.add(curGenWorth);
    }

    // Get seedlot data
    Seedlot seedlotInfo =
        seedlotRepository.findById(seedlotNumber).orElseThrow(SeedlotNotFoundException::new);

    List<Integer> seedlotCollectionList =
        seedlotCollectionMethodService.getAllSeedlotCollectionMethodsBySeedlot(seedlotInfo.getId());

    // Divide the seedlot data to each respective step
    SeedlotFormCollectionDto collectionStep =
        new SeedlotFormCollectionDto(
            seedlotInfo.getCollectionClientNumber(),
            seedlotInfo.getCollectionLocationCode(),
            seedlotInfo.getCollectionStartDate(),
            seedlotInfo.getCollectionEndDate(),
            seedlotInfo.getNumberOfContainers(),
            seedlotInfo.getContainerVolume(),
            seedlotInfo.getTotalConeVolume(),
            seedlotInfo.getComment(),
            seedlotCollectionList);

    List<SeedlotFormOwnershipDto> ownershipStep = loadOwnershipStep(seedlotInfo.getId());

    SeedlotFormInterimDto interimStep = seedlotFormStepMapper.toInterimDto(seedlotInfo);

    List<SeedlotOrchard> seedlotOrchards =
        seedlotOrchardService.getAllSeedlotOrchardBySeedlotNumber(seedlotInfo.getId());

    String primaryOrchardId = null;

    if (!seedlotOrchards.isEmpty()) {
      List<SeedlotOrchard> filteredPrimaryOrchard =
          seedlotOrchards.stream().filter(so -> so.getIsPrimary()).toList();

      primaryOrchardId =
          filteredPrimaryOrchard.isEmpty() ? null : filteredPrimaryOrchard.get(0).getOrchardId();
    }

    Optional<String> secondaryOrchardId = Optional.empty();

    if (seedlotOrchards.size() > 1 && !seedlotOrchards.get(1).getIsPrimary()) {
      secondaryOrchardId = Optional.of(seedlotOrchards.get(1).getOrchardId());
    }

    SeedlotFormOrchardDto orchardStep =
        new SeedlotFormOrchardDto(
            primaryOrchardId,
            secondaryOrchardId.orElse(null),
            seedlotInfo.getFemaleGameticContributionMethod(),
            seedlotInfo.getMaleGameticContributionMethod(),
            seedlotInfo.getProducedThroughControlledCross(),
            seedlotInfo.getProducedWithBiotechnologicalProcesses(),
            seedlotInfo.getPollenContaminationPresentInOrchard(),
            seedlotInfo.getPollenContaminationPercentage(),
            seedlotInfo.getPollenContaminantBreedingValue(),
            seedlotInfo.getPollenContaminationMethodCode());

    SeedlotFormExtractionDto extractionStep = seedlotFormStepMapper.toExtractionDto(seedlotInfo);

    SeedlotFormSmpParentOutsideDto smpParentOutsideDto =
        new SeedlotFormSmpParentOutsideDto(seedlotInfo.getParentsOutsideTheOrchardUsedInSmp());

    SeedlotAclassFormDto seedlotAclassFullInfo =
        new SeedlotAclassFormDto(
            new SeedlotFormSubmissionDto(
                collectionStep,
                ownershipStep,
                interimStep,
                orchardStep,
                parentTreesInfo,
                smpMixParentTreesInfo,
                smpParentOutsideDto,
                extractionStep,
                List.of(),
                null,
                List.of(),
                null,
                null),
            calculatedGenWorth,
            buildMeanGeomSeedlot(parentTreesInfo, smpMixParentTreesInfo, seedlotInfo),
            buildMeanGeomSmpMix(smpMixsData));

    SparLog.info("Seedlot registration info found for seedlot {}", seedlotNumber);
    return seedlotAclassFullInfo;
  }

  private GeospatialRespondDto buildMeanGeomSeedlot(
      List<SeedlotFormParentTreeSmpDto> orchardPtInfo,
      List<SeedlotFormParentTreeSmpDto> smpMixPtInfo,
      Seedlot seedlotInfo) {
    // Recompute the weighted orchard mean geospatial from the stored parent tree data so the value
    // shown on submitted/review screens matches the pre-submission calculation. If it can't be
    // recomputed (no parent trees or missing Oracle geospatial data), fall back to the mean that
    // was persisted on the seedlot's collection geospatial columns at submission time.
    if (!orchardPtInfo.isEmpty()) {
      PtValsCalReqDto ptVals =
          new PtValsCalReqDto(
              convertToPtVals(orchardPtInfo),
              convertToGeoRes(smpMixPtInfo),
              0,
              null,
              new SeedlotManagementBreedingValueDto());

      GeospatialRespondDto recomputed = parentTreeService.calcSeedlotMeanGeospatial(ptVals);
      if (recomputed != null) {
        return recomputed;
      }
    }

    return buildStoredMeanGeomSeedlot(seedlotInfo);
  }

  private GeospatialRespondDto buildStoredMeanGeomSeedlot(Seedlot seedlotInfo) {
    if (seedlotInfo.getCollectionLatitudeDeg() == null
        || seedlotInfo.getCollectionLongitudeDeg() == null) {
      return null;
    }
    return new GeospatialRespondDto(
        seedlotInfo.getCollectionLatitudeDeg(),
        seedlotInfo.getCollectionLatitudeMin(),
        seedlotInfo.getCollectionLatitudeSec(),
        seedlotInfo.getCollectionLongitudeDeg(),
        seedlotInfo.getCollectionLongitudeMin(),
        seedlotInfo.getCollectionLongitudeSec(),
        null,
        null,
        seedlotInfo.getCollectionElevation());
  }

  private GeospatialRespondDto buildMeanGeomSmpMix(List<SmpMix> smpMixsData) {
    if (smpMixsData.isEmpty()) {
      return null;
    }
    List<GeospatialRequestDto> smpMixIdAndProps = smpMixsData.stream()
        .map(smpMix -> new GeospatialRequestDto(
            (long) smpMix.getParentTreeId(), smpMix.getProportion()))
        .toList();
    try {
      return parentTreeService.calcMeanGeospatial(smpMixIdAndProps);
    } catch (PtGeoDataNotFoundException e) {
      SparLog.warn(
          "Oracle geospatial data unavailable for SMP mix parent trees: {}",
          e.getMessage());
      return null;
    }
  }

  /**
   * Update an entry in the Seedlot table.
   *
   * @param seedlotNumber the seedlot number of the seedlot to fetch the information
   * @return A Seedlot entity.
   * @throws SeedlotNotFoundException in case of seedlot not found error.
   * @throws SeedlotSourceNotFoundException in case of seedlot source not found error.
   */
  public Seedlot patchApplicantInfo(
      @NonNull String seedlotNumber, SeedlotApplicationPatchDto patchDto) {
    SparLog.info("Patching seedlot entry for seedlot number {}", seedlotNumber);

    Seedlot seedlotInfo =
        seedlotRepository.findById(seedlotNumber).orElseThrow(SeedlotNotFoundException::new);

    // This endpoint serves both classes, so the toggle can't be enforced by the
    // @RequiresSeedlotB interceptor; the class comes from the stored seedlot.
    if (isBclassSeedlot(seedlotInfo) && !featureFlagConfig.isSeedlotBclassEnabled()) {
      throw new FeatureDisabledException(FeatureFlagConfig.SEEDLOT_B_DISABLED_MESSAGE);
    }

    if (!patchDto.revisionCount().equals(seedlotInfo.getRevisionCount())) {
      SparLog.info("Seedlot number {} updated by another user", seedlotNumber);
      throw new SeedlotConflictDataException(seedlotNumber);
    }

    SparLog.info("Seedlot number {} found", seedlotNumber);

    updateApplicantAndSeedlot(seedlotInfo, patchDto);

    Seedlot seedlotSaved = seedlotRepository.save(seedlotInfo);
    SparLog.info("Seedlot number {} successfully patched", seedlotNumber);
    return seedlotSaved;
  }

  private void updateApplicantAndSeedlot(Seedlot seedlot, SeedlotApplicationPatchDto patchDto) {
    seedlot.setApplicantEmailAddress(patchDto.applicantEmailAddress());

    applySeedlotSource(seedlot, patchDto.seedlotSourceCode());

    seedlot.setSourceInBc(patchDto.bcSourceInd());

    // The field intendedForCrownLand == to be registered indicator.
    seedlot.setIntendedForCrownLand(patchDto.toBeRegistrdInd());
  }

  /**
   * Save or edit the entire {@link Seedlot} form with all steps.
   *
   * @param seedlotNumber The Seedlot identification
   * @param form The {@link SeedlotFormSubmissionDto} containing all form fields
   * @param isTscAdmin determines whether this operation is initiated by a tsc admin
   * @param isFromRegularForm determines where the request originated from. If it's from the regular
   *     form, with 6 steps, it also could be sent by someone from the TSC Admin.
   * @param statusOnSuccess the status to set if the operation is successful
   * @return A {@link SeedlotStatusResponseDto} with the seedlot number and status
   */
  @Transactional
  public SeedlotStatusResponseDto updateSeedlotWithForm(
      String seedlotNumber,
      SeedlotFormSubmissionDto form,
      boolean isTscAdmin,
      boolean isFromRegularForm,
      String statusOnSuccess) {

    StringBuilder sb = new StringBuilder();
    sb.append("Received request ");
    if (isTscAdmin) {
      sb.append("by TSC Admin ");
    }
    if (isFromRegularForm) {
      sb.append("from regular form ");
    } else {
      sb.append("from review form ");
    }
    sb.append("to update seedlot {}");

    SparLog.info(sb.toString(), seedlotNumber);

    Optional<Seedlot> seedlotEntity = seedlotRepository.findById(seedlotNumber);
    Seedlot seedlot = seedlotEntity.orElseThrow(SeedlotNotFoundException::new);

    String currentSeedlotStatus = seedlot.getSeedlotStatus().getSeedlotStatusCode();

    /*
     * This determines whether delete actions can be performed
     * non-tsc users can perform delete actions when the seedlot is in pending or incomplete status
     * TSC admins can perform delete actions without regard of the seedlot's status
     */
    boolean canDelete =
        currentSeedlotStatus.equals("PND") || currentSeedlotStatus.equals("INC") || isTscAdmin;

    // Validate the entire form before any mutation; throws 400 with all errors if invalid.
    // Scoped to the regular submission path; the TSC review/override path (isFromRegularForm=false)
    // is intentionally NOT validated here yet — see #716 spec open question (TSC review path).
    if (isFromRegularForm) {
      seedlotFormValidationService.validateSeedlotForm(seedlot, form);
    }

    /*
     * Merging entities script:
     * 1. Finds all for that seedlot
     * 2. Iterate over the result list
     * 3. If isEdit = true, Remove all existing entries except the seedlot row in the seedlot table
     * 4. Add new ones
     */

    // Object to hold data in memory, avoid querying same data
    final SeedlotSaveInMemoryDto inMemoryDto = new SeedlotSaveInMemoryDto();

    // Step 1 (Collection methods)
    // Update the Seedlot instance and tables [seedlot_collection_method]
    seedlotCollectionMethodService.saveSeedlotFormStep1(
        seedlot, form.seedlotFormCollectionDto(), canDelete);

    // step 2 (Seedlot Owners)
    // Update tables [seedlot_owner_quantity]
    seedlotOwnerQuantityService.saveSeedlotFormStep2(
        seedlot, form.seedlotFormOwnershipDtoList(), canDelete);

    // Step 3 (Interim)
    // Update the Seedlot instance only
    saveSeedlotFormStep3(seedlot, form.seedlotFormInterimDto());

    // Step 4 (Seedlot Orchards)
    // Update the Seedlot instance and tables [seedlot_orchard]
    seedlotOrchardService.saveSeedlotFormStep4(seedlot, form.seedlotFormOrchardDto(), canDelete);

    // Step 5 (Parent Tree, SMP Mix, Area of Use, Parent Tree Contribution)
    // Update the Seedlot instance and tables [
    //   seedlot_parent_tree_gen_qlty
    //   smp_mix_gen_qlty
    //   seedlot_parent_tree
    //   seedlot_parent_tree_smp_mix
    //   smp_mix
    //   seedlot_genetic_worth
    // ]
    saveSeedlotFormStep5(
        seedlot,
        form.seedlotFormParentTreeDtoList(),
        form.seedlotFormParentTreeSmpDtoList(),
        canDelete);

    // Step 6 (Extraction)
    // Update the Seedlot instance only
    saveSeedlotFormStep6(seedlot, form.seedlotFormExtractionDto());

    // Update the Seedlot instance only
    // Fetch data from Oracle to get the primary Seed Plan Unit id
    setBecValues(seedlot, form.seedlotFormOrchardDto().primaryOrchardId(), inMemoryDto);

    if (isFromRegularForm) {
      // Update the Seedlot instance and table seedlot_genetic_worth
      // Calculate Ne value (effective population size)
      // Calculate Mean GeoSpatial (for SMP Mix, mean latitude, mean longitude, mean elevation)
      // Calculate Seedlot GeoSpatial (for Seedlot, mean latitude, mean longitude, mean elevation)
      // Calculate Genetic Worth
      // Update Seedlot Ne, collection elevation, and collection lat long
      // Saves the Seedlot calculated Genetic Worth
      setParentTreeContribution(
          seedlot,
          form.seedlotFormParentTreeDtoList(),
          form.seedlotFormParentTreeSmpDtoList(),
          form.seedlotFormSmpParentOutsideDto().smpParentsOutside(),
          form.seedlotFormOrchardDto().contaminantPollenBv());

      // If there is no area of use data already set:
      // Update elevation min max, latitude min max, longitude min max, and SPZ
      // Set values in the Seedlot instance and update tables [seedlot_seed_plan_zone]
      // Fetch data from Oracle to get the active Seed Plan Unit id
      if (!hasAreaOfUseData(seedlot)) {
        SparLog.info("Area of Use data has NOT been set previously, setting area of use data");
        setAreaOfUse(seedlot, form.seedlotFormOrchardDto().primaryOrchardId());
      } else {
        // Area of Use was set on a prior save; the collection mean above may have
        // changed, so recompute the mean elevation/lat/long for SPRR048.
        SeedlotMeanGeoCalculator.applyMeanAreaOfUse(seedlot);
      }
    } else {
      updateApplicantAndSeedlot(seedlot, form.applicantAndSeedlotInfo());
      // Override Seedlot elevation min max, latitude min max, and longitude min max (area of use)
      // Set values in the Seedlot instance only
      tscAdminService.overrideElevLatLongMinMax(seedlot, form.seedlotReviewElevationLatLong());

      // Override table [seedlot_seed_plan_zone] with values by the TSC (not fetching from Oracle)
      tscAdminService.overrideAreaOfUse(seedlot, form.seedlotReviewSeedPlanZones());

      // Override Seedlot Ne, collection elevation, and collection lat long
      // Set values in the Seedlot instance only
      tscAdminService.overrideSeedlotCollElevLatLong(seedlot, form.seedlotReviewGeoInformation());

      // Recompute seedlot mean elevation/lat/long now that the TSC has revised the
      // area-of-use min/max and the collection mean (legacy SPRR048 reads these mean cols).
      SeedlotMeanGeoCalculator.applyMeanAreaOfUse(seedlot);

      // Override Seedlot Genetic Worth values
      seedlotGeneticWorthService.overrideSeedlotGenWorth(seedlot, form.seedlotReviewGeneticWorth());
    }

    // Only set declaration info for pending seedlots
    // Update the Seedlot instance only
    if (currentSeedlotStatus.equals("PND")) {
      setSeedlotDeclaredInfo(seedlot);
    }

    // Update the Seedlot instance only
    setSeedlotStatus(seedlot, statusOnSuccess);

    SparLog.info("Saving the Seedlot Entity for seedlot number {}", seedlotNumber);
    seedlotRepository.save(seedlot);

    SparLog.info("Seedlot entity and related tables successfully saved.");
    return new SeedlotStatusResponseDto(
        seedlotNumber, seedlot.getSeedlotStatus().getSeedlotStatusCode());
  }

  private void setBecValues(
      Seedlot seedlot, String primaryOrchardId, SeedlotSaveInMemoryDto inMemoryDto) {
    SparLog.info("Begin to set BEC values");

    OrchardDto orchardDto =
        oracleApiProvider
            .findOrchardById(primaryOrchardId)
            .orElseThrow(OracleApiProviderException::new);

    ActiveOrchardSpuEntity primarySeedPlanUnit =
        orchardService
            .findSpuIdByOrchard(primaryOrchardId)
            .orElseThrow(NoSpuForOrchardException::new);

    Integer primarySpuId = primarySeedPlanUnit.getSeedPlanningUnitId();
    inMemoryDto.setPrimarySpuId(primarySpuId);

    // Not sure why it's called Bgc in seedlot instead of Bec in orchard
    seedlot.setBgcZoneCode(orchardDto.getBecZoneCode());
    seedlot.setBgcZoneDescription(orchardDto.getBecZoneDescription());
    seedlot.setBgcSubzoneCode(orchardDto.getBecSubzoneCode());
    seedlot.setVariant(orchardDto.getVariant());
    seedlot.setBecVersionId(orchardDto.getBecVersionId());
    seedlot.setSeedPlanUnitId(primarySpuId);

    SparLog.info("BEC values set");
  }

  /**
   * Computes the weighted SMP mix breeding values that feed the SMP contribution term of the
   * genetic worth calculation.
   *
   * <p>The calculator multiplies each SMP breeding value by SMP success and the female crop
   * contribution, so an all-zero value silently removes the SMP contribution from the persisted
   * genetic worth. Mirrors what the registration form computes client-side: for each trait, the
   * sum over the SMP mix rows of {@code geneticQualityValue * proportion}, where proportion is the
   * row's share of the total volume (0-1).
   *
   * @param smpPtDtoList the submitted SMP mix parent trees, each carrying its proportion and
   *     genetic qualities; may be null or empty
   * @return the per-trait weighted SMP breeding values, all zero when there is no SMP mix
   */
  static SeedlotManagementBreedingValueDto calculateSmpMixBreedingValues(
      List<SeedlotFormParentTreeSmpDto> smpPtDtoList) {
    Map<String, BigDecimal> weightedByTrait = new HashMap<>();

    if (smpPtDtoList != null) {
      for (SeedlotFormParentTreeSmpDto smpPt : smpPtDtoList) {
        BigDecimal proportion = smpPt.proportion();
        if (proportion == null || smpPt.parentTreeGeneticQualities() == null) {
          continue;
        }
        for (ParentTreeGeneticQualityDto genQual : smpPt.parentTreeGeneticQualities()) {
          if (genQual.geneticWorthCode() == null || genQual.geneticQualityValue() == null) {
            continue;
          }
          weightedByTrait.merge(
              genQual.geneticWorthCode().toLowerCase(java.util.Locale.ROOT),
              genQual.geneticQualityValue().multiply(proportion),
              BigDecimal::add);
        }
      }
    }

    return new SeedlotManagementBreedingValueDto(
        traitValue(weightedByTrait, "ad"),
        traitValue(weightedByTrait, "dfs"),
        traitValue(weightedByTrait, "dfu"),
        traitValue(weightedByTrait, "dfw"),
        traitValue(weightedByTrait, "dsb"),
        traitValue(weightedByTrait, "dsc"),
        traitValue(weightedByTrait, "dsg"),
        traitValue(weightedByTrait, "gvo"),
        traitValue(weightedByTrait, "iws"),
        traitValue(weightedByTrait, "wdu"),
        traitValue(weightedByTrait, "wve"),
        traitValue(weightedByTrait, "wwd"));
  }

  private static Double traitValue(Map<String, BigDecimal> weightedByTrait, String traitCode) {
    BigDecimal value = weightedByTrait.get(traitCode);
    return value == null ? 0.0 : value.doubleValue();
  }

  private void setParentTreeContribution(
      Seedlot seedlot,
      List<SeedlotFormParentTreeSmpDto> orchardPtDtoList,
      List<SeedlotFormParentTreeSmpDto> smpPtDtoList,
      Integer smpParentsOutside,
      BigDecimal contaminantPollenBv) {

    SparLog.info("Begin to set parent trees contribution");
    List<OrchardParentTreeValsDto> orchardPtVals = convertToPtVals(orchardPtDtoList);
    List<GeospatialRequestDto> smpMixIdAndProps = convertToGeoRes(smpPtDtoList);

    PtValsCalReqDto ptValsCalReqDto =
        new PtValsCalReqDto(
            orchardPtVals, smpMixIdAndProps, smpParentsOutside,
                contaminantPollenBv, calculateSmpMixBreedingValues(smpPtDtoList));

    PtCalculationResDto ptCalculationResDto = parentTreeService.calculatePtVals(ptValsCalReqDto);

    GeospatialRespondDto collectionGeoData =
        ptCalculationResDto.calculatedPtVals().getGeospatialData();

    // Ne value
    if (!ValueUtil.isValueEqual(
        ptCalculationResDto.calculatedPtVals().getNeValue(),
        seedlot.getEffectivePopulationSize())) {
      seedlot.setEffectivePopulationSize(ptCalculationResDto.calculatedPtVals().getNeValue());
    }

    // Elevation
    seedlot.setCollectionElevation(collectionGeoData.getMeanElevation());

    // Latitude DMS
    seedlot.setCollectionLatitudeDeg(collectionGeoData.getMeanLatitudeDegree());
    seedlot.setCollectionLatitudeMin(collectionGeoData.getMeanLatitudeMinute());
    seedlot.setCollectionLatitudeSec(collectionGeoData.getMeanLatitudeSecond());

    // Longitude DMS
    seedlot.setCollectionLongitudeDeg(collectionGeoData.getMeanLongitudeDegree());
    seedlot.setCollectionLongitudeMin(collectionGeoData.getMeanLongitudeMinute());
    seedlot.setCollectionLongitudeSec(collectionGeoData.getMeanLongitudeSecond());
    SparLog.info("Parent trees contribution set");

    SparLog.info("Saving Seedlot genetic worth calculated values");
    seedlotGeneticWorthService.saveSeedlotGenWorth(seedlot, ptCalculationResDto.geneticTraits());

    seedlot.setParentsOutsideTheOrchardUsedInSmp(smpParentsOutside);
    if (!ValueUtil.isValueEqual(seedlot.getPollenContaminantBreedingValue(), contaminantPollenBv)) {
      seedlot.setPollenContaminantBreedingValue(contaminantPollenBv);
    }
    seedlot.setNonOrchardPollenContaminationPercentage(
        ptCalculationResDto.orchardContaminationPct().intValue());

    seedlot.setSmpSuccessPercentage(ptCalculationResDto.smpSuccessPct().intValue());
  }

  private List<OrchardParentTreeValsDto> convertToPtVals(
      List<SeedlotFormParentTreeSmpDto> orchardPtDtoList) {
    List<OrchardParentTreeValsDto> converted = new ArrayList<>();

    orchardPtDtoList.stream()
        .forEach(
            orchardPtDto -> {
              OrchardParentTreeValsDto toAdd =
                  new OrchardParentTreeValsDto(
                      orchardPtDto.parentTreeId().toString(),
                      orchardPtDto.parentTreeNumber(),
                      orchardPtDto.coneCount(),
                      orchardPtDto.pollenCount(),
                      // Default to 0 so the calculation stays null-safe when reconstructing the
                      // request from stored parent tree data (these can be null in the DB).
                      orchardPtDto.smpSuccessPct() == null ? 0 : orchardPtDto.smpSuccessPct(),
                      orchardPtDto.nonOrchardPollenContamPct() == null
                          ? 0
                          : orchardPtDto.nonOrchardPollenContamPct(),
                      getGeneticTraitList(orchardPtDto.parentTreeGeneticQualities()));
              converted.add(toAdd);
            });

    return converted;
  }

  private List<GeospatialRequestDto> convertToGeoRes(
      List<SeedlotFormParentTreeSmpDto> smpPtDtoList) {
    List<GeospatialRequestDto> geoList = new ArrayList<>();

    smpPtDtoList.stream()
        .forEach(
            smpDto -> {
              GeospatialRequestDto toAdd =
                  new GeospatialRequestDto(
                      Long.valueOf(smpDto.parentTreeId()), smpDto.proportion());
              geoList.add(toAdd);
            });

    return geoList;
  }

  private List<GeneticWorthTraitsDto> getGeneticTraitList(
      List<ParentTreeGeneticQualityDto> genQualList) {
    List<GeneticWorthTraitsDto> genTraitList = new ArrayList<>();

    genQualList.stream()
        .forEach(
            genQual -> {
              GeneticWorthTraitsDto toAdd =
                  new GeneticWorthTraitsDto(
                      genQual.geneticWorthCode(), genQual.geneticQualityValue(), null, null);
              genTraitList.add(toAdd);
            });

    return genTraitList;
  }

  private boolean hasAreaOfUseData(Seedlot seedlot) {
    return seedlot.getElevationMax() != null
        || seedlot.getElevationMin() != null
        || seedlot.getLatitudeDegMax() != null
        || seedlot.getLatitudeDegMin() != null
        || seedlot.getLatitudeMinMax() != null
        || seedlot.getLatitudeMinMin() != null
        || seedlot.getLatitudeSecMax() != null
        || seedlot.getLatitudeSecMin() != null
        || seedlot.getLongitudeDegMax() != null
        || seedlot.getLongitudeDegMin() != null
        || seedlot.getLongitudeMinMax() != null
        || seedlot.getLongitudeMinMin() != null
        || seedlot.getLongitudeSecMax() != null
        || seedlot.getLongitudeSecMin() != null
        || seedlot.getAreaOfUseComment() != null;
  }

  /**
   * Reference Legacy Procedure: get_tested_area_of_use_geog from database/ddl/pkg/SPR_SEEDLOT.PKS.
   *
   * @param seedlot the seedlot object to set data to
   * @param primaryOrchardId the primary orchard Id to find the spu for
   */
  private void setAreaOfUse(
      Seedlot seedlot, String primaryOrchardId) {
    SparLog.info("Begin to set Area of Use values");

    ActiveOrchardSpuEntity activeSpuEntity =
        orchardService
            .findSpuIdByOrchardWithActive(primaryOrchardId, true)
            .orElseThrow(NoSpuForOrchardException::new);
    Integer activeSpuId = activeSpuEntity.getSeedPlanningUnitId();

    AreaOfUseDto areaOfUseDto =
        oracleApiProvider
            .getAreaOfUseData(activeSpuId)
            .orElseThrow(OracleApiProviderException::new);

    // Elevation
    seedlot.setElevationMax(areaOfUseDto.getAreaOfUseSpuGeoDto().getElevationMax());
    seedlot.setElevationMin(areaOfUseDto.getAreaOfUseSpuGeoDto().getElevationMin());

    // Latitude Degree, use collection mean if value is null
    Integer testedLatDegMax = areaOfUseDto.getAreaOfUseSpuGeoDto().getLatitudeDegreesMax();
    Integer collectionLatDegMean = seedlot.getCollectionLatitudeDeg();
    if (testedLatDegMax == null) {
      seedlot.setLatitudeDegMax(collectionLatDegMean);
    } else {
      seedlot.setLatitudeDegMax(testedLatDegMax);
    }

    Integer testedLatDegMin = areaOfUseDto.getAreaOfUseSpuGeoDto().getLatitudeDegreesMin();
    if (testedLatDegMin == null) {
      seedlot.setLatitudeDegMin(collectionLatDegMean);
    } else {
      seedlot.setLatitudeDegMin(testedLatDegMin);
    }

    // Latitude Minute, use collection mean if value is null
    Integer testedLatMinutesMax = areaOfUseDto.getAreaOfUseSpuGeoDto().getLatitudeMinutesMax();
    Integer collectionLatMinMean = seedlot.getCollectionLatitudeMin();
    if (testedLatMinutesMax == null) {
      seedlot.setLatitudeMinMax(collectionLatMinMean);
    } else {
      seedlot.setLatitudeMinMax(testedLatMinutesMax);
    }

    Integer testedLatMinutesMin = areaOfUseDto.getAreaOfUseSpuGeoDto().getLatitudeMinutesMin();
    if (testedLatMinutesMin == null) {
      seedlot.setLatitudeMinMin(collectionLatMinMean);
    } else {
      seedlot.setLatitudeMinMin(testedLatMinutesMin);
    }

    // Latitude second = 0, legacy spar does not provide a min max for seconds, collection
    // lat/long second is not calculated and is defaulted to 0 since it's not accurate to use.
    seedlot.setLatitudeSecMax(0);
    seedlot.setLatitudeSecMin(0);

    // Longitude data is not provided in A-Class tested parent tree area of use, default to
    // collection data
    seedlot.setLongitudeDegMax(seedlot.getCollectionLongitudeDeg());
    seedlot.setLongitudeDegMin(seedlot.getCollectionLongitudeDeg());

    seedlot.setLongitudeMinMax(seedlot.getCollectionLongitudeMin());
    seedlot.setLongitudeMinMin(seedlot.getCollectionLongitudeMin());
    // Seconds default to 0
    seedlot.setLongitudeSecMax(0);
    seedlot.setLongitudeSecMin(0);

    // STEP 5: derive seedlot mean elevation/lat/long from min/max & collection mean.
    // Without this the seedlot.elevation column is left NULL and legacy reports
    // (e.g. SPRR048 Short Form) silently exclude the row.
    SeedlotMeanGeoCalculator.applyMeanAreaOfUse(seedlot);

    // Set SPZs
    List<SeedlotSeedPlanZoneEntity> spzSaveList = new ArrayList<>();
    GeneticClassEntity genAclass =
        geneticClassRepository.findById("A").orElseThrow(GeneticClassNotFoundException::new);
    AuditInformation currentUser = new AuditInformation(loggedUserService.getLoggedUserId());
    areaOfUseDto.getSpzList().stream()
        .forEach(
            spzDto -> {
              SeedlotSeedPlanZoneEntity sspzToSave =
                  new SeedlotSeedPlanZoneEntity(
                      seedlot,
                      spzDto.getCode(),
                      genAclass,
                      spzDto.getIsPrimary(),
                      spzDto.getDescription());
              sspzToSave.setAuditInformation(currentUser);
              spzSaveList.add(sspzToSave);
            });
    seedlotSeedPlanZoneRepository.saveAll(spzSaveList);

    SparLog.info("Area of Use values set");
  }

  /**
   * Retrieve all B-class form data for a submitted seedlot (mirrors A-class full-form).
   *
   * @param seedlotNumber the seedlot number to fetch
   * @return a {@link SeedlotBclassFormDto} with all form step data
   */
  public SeedlotBclassFormDto getBclassSeedlotFormInfo(@NonNull String seedlotNumber) {
    Seedlot seedlot =
        seedlotRepository.findById(seedlotNumber).orElseThrow(SeedlotNotFoundException::new);

    loggedUserService.verifySeedlotAccessPrivilege(seedlot.getApplicantClientNumber());
    return buildBclassFormData(seedlot);
  }

  /**
   * Builds B-class form data from an already-loaded seedlot. Caller is responsible for access
   * checks.
   *
   * @param seedlot the seedlot entity
   * @return a {@link SeedlotBclassFormDto} with all form step data
   */
  public SeedlotBclassFormDto buildBclassFormData(@NonNull Seedlot seedlot) {
    SparLog.info("Retrieving complete B-class form info for seedlot {}", seedlot.getId());
    String seedlotNumber = seedlot.getId();

    SeedlotCollectionGeometryDto geometryDto = loadCollectionGeometryOrNull(seedlotNumber);

    List<Integer> coneCollectionMethodCodes =
        seedlotCollectionMethodService.getAllSeedlotCollectionMethodsBySeedlot(seedlot.getId());

    SeedlotFormCollectionDtoClassB collectionStep =
        seedlotFormCollectionBclassMapper.toDto(
            seedlot,
            geometryDto != null ? geometryDto.geometryGeoJson() : null,
            coneCollectionMethodCodes);

    List<SeedlotFormOwnershipDto> ownershipStep = loadOwnershipStep(seedlot.getId());

    SeedlotFormInterimDto interimStep = seedlotFormStepMapper.toInterimDto(seedlot);

    SeedlotFormExtractionDto extractionStep = seedlotFormStepMapper.toExtractionDto(seedlot);

    List<SeedPlanZoneDto> aouSpzList = loadBclassAouSpzList(seedlotNumber);

    List<SeedlotOverrideDto> overrides = seedlotOverrideService.getOverrides(seedlotNumber);

    SparLog.info("B-class form info assembled for seedlot {}", seedlotNumber);
    return new SeedlotBclassFormDto(
        collectionStep,
        ownershipStep,
        interimStep,
        extractionStep,
        geometryDto,
        aouSpzList,
        overrides);
  }

  /**
   * Materializes the B-class wizard draft to the normalized tables (mirrors
   * {@code updateSeedlotWithForm} for A-class but without parent trees / genetic worth).
   *
   * @param seedlotNumber the seedlot to submit
   * @param form the full B-class form payload
   * @param isTscAdmin whether the caller is a TSC admin (governs whether delete is allowed)
   * @return a {@link SeedlotStatusResponseDto} with the new status
   */
  @Transactional
  public SeedlotStatusResponseDto submitSeedlotFormClassB(
      @NonNull String seedlotNumber, SeedlotFormSubmissionDtoClassB form, boolean isTscAdmin) {

    SparLog.info("Submitting B-class form for seedlot {}", seedlotNumber);

    Seedlot seedlot =
        seedlotRepository.findById(seedlotNumber).orElseThrow(SeedlotNotFoundException::new);

    loggedUserService.verifySeedlotAccessPrivilege(seedlot.getApplicantClientNumber());

    seedlotFormValidationService.validateBclassSeedlotForm(seedlot, form);

    String currentStatus = seedlot.getSeedlotStatus().getSeedlotStatusCode();
    boolean canDelete = currentStatus.equals("PND") || currentStatus.equals("INC") || isTscAdmin;

    SeedlotFormCollectionDtoClassB col = form.seedlotFormCollectionDto();
    // Area-of-use fields in the request are ignored by the mapper: the stored values are kept.
    seedlotFormCollectionBclassMapper.applyToSeedlot(col, seedlot);
    // Except the area of use comment, which TSC admins may edit (legacy: tree seed centre admins
    // only); for anyone else the stored comment is kept.
    if (isTscAdmin) {
      String comment = col.areaOfUseComment();
      seedlot.setAreaOfUseComment(comment == null || comment.isBlank() ? null : comment.strip());
    }

    seedlotCollectionMethodService.saveConeCollectionMethods(
        seedlot, col.coneCollectionMethodCodes(), canDelete);

    // Legacy recalc_all order: derive area of use (get_area_of_use), then set the mean area of
    // use (set_mean_area_of_use_geography).
    bclassAreaOfUseService.deriveAreaOfUse(seedlot, currentStatus);
    SeedlotMeanGeoCalculator.applyMeanAreaOfUse(seedlot);

    // Ownership (step 2 – reuses A-class service)
    seedlotOwnerQuantityService.saveSeedlotFormStep2(
        seedlot, form.seedlotFormOwnershipDtoList(), canDelete);

    // Interim (step 3)
    saveSeedlotFormStep3(seedlot, form.seedlotFormInterimDto());

    // Extraction (step 4 for B-class – equivalent to step 6 for A-class)
    saveSeedlotFormStep6(seedlot, form.seedlotFormExtractionDto());

    // Area-of-use SPZs and genetic worth come from deriveAreaOfUse above, never the request.

    // Collection geometry (optional polygon). Null/blank GeoJSON deletes any
    // existing PostGIS row; this runs in the same transaction as deleteForm below.
    String userId = loggedUserService.getLoggedUserId();
    seedlotCollectionGeometryService.saveOrUpdate(
        seedlot, col.collectionGeometryGeoJson(), userId);

    // Overrides: updated in place, added or removed to match the form.
    seedlotOverrideService.applyOverrides(seedlot, form.overrides(), userId);

    if (currentStatus.equals("PND") || currentStatus.equals("INC")) {
      setSeedlotDeclaredInfo(seedlot);
    }

    // Status → SUB
    setSeedlotStatus(seedlot, Constants.SUBMITTED_SEEDLOT_STATUS);

    seedlot.setAuditInformation(new AuditInformation(userId));
    seedlotRepository.save(seedlot);

    saveSeedlotFormService.deleteForm(seedlotNumber);

    SparLog.info("B-class seedlot {} submitted successfully", seedlotNumber);
    return new SeedlotStatusResponseDto(
        seedlotNumber, seedlot.getSeedlotStatus().getSeedlotStatusCode());
  }

  private void setSeedlotStatus(Seedlot seedlot, String newStatus) {
    Optional<SeedlotStatusEntity> sseOptional =
        seedlotStatusService.getValidSeedlotStatus(newStatus);
    if (sseOptional.isEmpty()) {
      throw new SeedlotStatusNotFoundException();
    }
    seedlot.setSeedlotStatus(sseOptional.get());
  }

  private void setSeedlotDeclaredInfo(Seedlot seedlot) {
    String userId = loggedUserService.getLoggedUserId();
    DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    seedlot.setDeclarationOfTrueInformationUserId(userId);
    seedlot.setDeclarationOfTrueInformationTimestamp(LocalDateTime.now(Clock.systemUTC()));

    SparLog.info(
        "Declaration data set, for seedlot {} for user {} at {}",
        seedlot.getId(),
        seedlot.getDeclarationOfTrueInformationUserId(),
        dtf.format(seedlot.getDeclarationOfTrueInformationTimestamp()));
  }

  private void saveSeedlotFormStep3(Seedlot seedlot, SeedlotFormInterimDto formStep3) {
    SparLog.info(
        "Saving Seedlot Form Step 3-Interim Storage for seedlot number {}", seedlot.getId());

    seedlot.setInterimStorageClientNumber(formStep3.intermStrgClientNumber());
    seedlot.setInterimStorageLocationCode(formStep3.intermStrgLocnCode());
    if (!ValueUtil.isValueEqual(
        seedlot.getInterimStorageStartDate(), formStep3.intermStrgStDate())) {
      seedlot.setInterimStorageStartDate(formStep3.intermStrgStDate());
    }
    if (!ValueUtil.isValueEqual(
        seedlot.getInterimStorageEndDate(), formStep3.intermStrgEndDate())) {
      seedlot.setInterimStorageEndDate(formStep3.intermStrgEndDate());
    }
    seedlot.setInterimStorageFacilityCode(formStep3.intermFacilityCode());
    // If the facility type is Other, then a description is required.
    SparLog.info("{} FACILITY TYPE CODE", formStep3.intermFacilityCode());
    SparLog.info("FACILITY TYPE Desc", formStep3.intermOtherFacilityDesc());
    if ("OTH".equals(formStep3.intermFacilityCode())) {
      SparLog.info("equal to OTH");
      if (formStep3.intermOtherFacilityDesc() == null
          || formStep3.intermOtherFacilityDesc().isEmpty()) {
        throw new SeedlotFormValidationException(
            "Invalid interim step data: Storage facility type description is needed for facility"
                + " type 'Other'. ");
      }
      seedlot.setInterimStorageOtherFacilityDesc(formStep3.intermOtherFacilityDesc());
    }
  }

  private void saveSeedlotFormStep5(
      Seedlot seedlot,
      List<SeedlotFormParentTreeSmpDto> seedlotFormParentTreeDtoList,
      List<SeedlotFormParentTreeSmpDto> seedlotFormParentTreeSmpDtoList,
      boolean canDelete) {
    SparLog.info(
        "Saving Seedlot Form Step-5 Parent Tree SMP Mix for seedlot number {}", seedlot.getId());

    seedlotParentTreeService.saveSeedlotFormStep5(seedlot, seedlotFormParentTreeDtoList, canDelete);
    seedlotParentTreeGeneticQualityService.saveSeedlotFormStep5(
        seedlot, seedlotFormParentTreeDtoList);

    // SMP Mix information is optional, so the array may be empty,
    // in this case there is no need to save the list
    if (!seedlotFormParentTreeSmpDtoList.isEmpty()) {
      smpMixService.saveSeedlotFormStep5(seedlot, seedlotFormParentTreeSmpDtoList);
      smpMixGeneticQualityService.saveSeedlotFormStep5(seedlot, seedlotFormParentTreeSmpDtoList);
      seedlotParentTreeSmpMixService.saveSeedlotFormStep5(
          seedlot, seedlotFormParentTreeSmpDtoList, canDelete);
    } else {
      SparLog.info("No SmpMix data for seedlot number {}", seedlot.getId());
    }
  }

  private void saveSeedlotFormStep6(Seedlot seedlot, SeedlotFormExtractionDto formStep6) {
    SparLog.info(
        "Saving Seedlot Form Step 6-Extraction Storage for seedlot number {}", seedlot.getId());

    seedlot.setExtractionClientNumber(formStep6.extractoryClientNumber());
    seedlot.setExtractionLocationCode(formStep6.extractoryLocnCode());
    if (!ValueUtil.isValueEqual(seedlot.getExtractionStartDate(), formStep6.extractionStDate())) {
      seedlot.setExtractionStartDate(formStep6.extractionStDate());
    }
    if (!ValueUtil.isValueEqual(seedlot.getExtractionEndDate(), formStep6.extractionEndDate())) {
      seedlot.setExtractionEndDate(formStep6.extractionEndDate());
    }

    seedlot.setStorageClientNumber(formStep6.storageClientNumber());
    seedlot.setStorageLocationCode(formStep6.storageLocnCode());
    if (!ValueUtil.isValueEqual(
        seedlot.getTemporaryStorageStartDate(), formStep6.temporaryStrgStartDate())) {
      seedlot.setTemporaryStorageStartDate(formStep6.temporaryStrgStartDate());
    }
    if (!ValueUtil.isValueEqual(
        seedlot.getTemporaryStorageEndDate(), formStep6.temporaryStrgEndDate())) {
      seedlot.setTemporaryStorageEndDate(formStep6.temporaryStrgEndDate());
    }
  }
}
