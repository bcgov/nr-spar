package ca.bc.gov.backendstartapi.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.bc.gov.backendstartapi.config.FeatureFlagConfig;
import ca.bc.gov.backendstartapi.dto.GeneticWorthTraitsDto;
import ca.bc.gov.backendstartapi.dto.GeospatialRespondDto;
import ca.bc.gov.backendstartapi.dto.OrchardDto;
import ca.bc.gov.backendstartapi.dto.ParentTreeGeneticQualityDto;
import ca.bc.gov.backendstartapi.dto.SeedPlanZoneDto;
import ca.bc.gov.backendstartapi.dto.SeedlotAclassFormDto;
import ca.bc.gov.backendstartapi.dto.SeedlotApplicationPatchDto;
import ca.bc.gov.backendstartapi.dto.SeedlotBclassDetailDto;
import ca.bc.gov.backendstartapi.dto.SeedlotBclassFormDto;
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
import ca.bc.gov.backendstartapi.dto.SeedlotOverrideDto;
import ca.bc.gov.backendstartapi.dto.SeedlotReviewElevationLatLongDto;
import ca.bc.gov.backendstartapi.dto.SeedlotReviewGeoInformationDto;
import ca.bc.gov.backendstartapi.dto.SeedlotReviewSeedPlanZoneDto;
import ca.bc.gov.backendstartapi.dto.SeedlotStatusResponseDto;
import ca.bc.gov.backendstartapi.dto.SeedlotValidationError;
import ca.bc.gov.backendstartapi.dto.oracle.SuperiorProvenanceDto;
import ca.bc.gov.backendstartapi.entity.ActiveOrchardSpuEntity;
import ca.bc.gov.backendstartapi.entity.ConeCollectionMethodEntity;
import ca.bc.gov.backendstartapi.entity.GeneticClassEntity;
import ca.bc.gov.backendstartapi.entity.GeneticWorthEntity;
import ca.bc.gov.backendstartapi.entity.MethodOfPaymentEntity;
import ca.bc.gov.backendstartapi.entity.SeedlotGeneticWorth;
import ca.bc.gov.backendstartapi.entity.SeedlotParentTree;
import ca.bc.gov.backendstartapi.entity.SeedlotParentTreeGeneticQuality;
import ca.bc.gov.backendstartapi.entity.SeedlotParentTreeSmpMix;
import ca.bc.gov.backendstartapi.entity.SeedlotSeedPlanZoneEntity;
import ca.bc.gov.backendstartapi.entity.SeedlotSourceEntity;
import ca.bc.gov.backendstartapi.entity.SeedlotStatusEntity;
import ca.bc.gov.backendstartapi.entity.SmpMix;
import ca.bc.gov.backendstartapi.entity.embeddable.AuditInformation;
import ca.bc.gov.backendstartapi.entity.embeddable.EffectiveDateRange;
import ca.bc.gov.backendstartapi.entity.seedlot.Seedlot;
import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotCollectionMethod;
import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotOrchard;
import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotOwnerQuantity;
import ca.bc.gov.backendstartapi.exception.ClientIdForbiddenException;
import ca.bc.gov.backendstartapi.exception.FeatureDisabledException;
import ca.bc.gov.backendstartapi.exception.GeneticClassNotFoundException;
import ca.bc.gov.backendstartapi.exception.InvalidSeedlotRequestException;
import ca.bc.gov.backendstartapi.exception.OracleApiProviderException;
import ca.bc.gov.backendstartapi.exception.PtGeoDataNotFoundException;
import ca.bc.gov.backendstartapi.exception.SeedlotConflictDataException;
import ca.bc.gov.backendstartapi.exception.SeedlotNotFoundException;
import ca.bc.gov.backendstartapi.exception.SeedlotSourceNotFoundException;
import ca.bc.gov.backendstartapi.exception.SeedlotStatusNotFoundException;
import ca.bc.gov.backendstartapi.exception.SeedlotSubmissionValidationException;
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.junit.jupiter.SpringExtension;

@ExtendWith(SpringExtension.class)
class SeedlotServiceTest {

  @Mock SeedlotRepository seedlotRepository;

  @Mock SeedlotSourceRepository seedlotSourceRepository;

  @Mock GeneticClassRepository geneticClassRepository;

  @Mock LoggedUserService loggedUserService;

  @Mock SeedlotCollectionMethodService seedlotCollectionMethodService;

  @Mock SeedlotOwnerQuantityService seedlotOwnerQuantityService;

  @Mock SeedlotOrchardService seedlotOrchardService;

  @Mock SeedlotParentTreeService seedlotParentTreeService;

  @Mock SeedlotParentTreeGeneticQualityService seedlotParentTreeGeneticQualityService;

  @Mock SeedlotGeneticWorthService seedlotGeneticWorthService;

  @Mock SmpMixService smpMixService;

  @Mock SmpMixGeneticQualityService smpMixGeneticQualityService;

  @Mock SeedlotParentTreeSmpMixService seedlotParentTreeSmpMixService;

  @Mock SeedlotStatusService seedlotStatusService;

  @Mock OrchardService orchardService;

  @Mock SeedlotSeedPlanZoneRepository seedlotSeedPlanZoneRepository;

  @Mock ParentTreeService parentTreeService;

  @Mock TscAdminService tscAdminService;

  @Mock Provider oracleApiProvider;

  @Mock SeedlotFormValidationService seedlotFormValidationService;

  @Mock SeedlotCollectionGeometryRepository seedlotCollectionGeometryRepository;

  @Mock SeedlotOverrideService seedlotOverrideService;

  @Mock SeedlotCollectionGeometryService seedlotCollectionGeometryService;

  @Mock SeedlotFormCollectionBclassMapper seedlotFormCollectionBclassMapper;

  private final SeedlotFormStepMapper seedlotFormStepMapper =
      Mappers.getMapper(SeedlotFormStepMapper.class);

  @Mock SaveSeedlotFormService saveSeedlotFormService;

  @Mock BclassAreaOfUseService bclassAreaOfUseService;

  private SeedlotService seedlotService;

  private static final String SEEDLOT_NOT_FOUND_STR = "404 NOT_FOUND \"Seedlot doesn't exist\"";

  private static final EffectiveDateRange DATE_RANGE =
      new EffectiveDateRange(LocalDate.now(), LocalDate.now());

  private SeedlotCreateDto createSeedlotDto() {
    return new SeedlotCreateDto(
        "00012797", "01", "user.lastname@domain.com", "FDI", "TPT", true, true, 'A');
  }

  private ParentTreeGeneticQualityDto createParentTreeGenQuaDto() {
    return new ParentTreeGeneticQualityDto("BV", "GVO", new BigDecimal("18"), null, null);
  }

  private SeedlotFormParentTreeSmpDto createParentTreeDto(Integer parentTreeId) {
    ParentTreeGeneticQualityDto ptgqDto = createParentTreeGenQuaDto();
    return new SeedlotFormParentTreeSmpDto(
        "85",
        parentTreeId,
        "87",
        new BigDecimal("1"),
        new BigDecimal("5"),
        6,
        2,
        50,
        new BigDecimal("100"),
        List.of(ptgqDto));
  }

  private SeedlotService buildService(boolean seedlotBclassEnabled) {
    return new SeedlotService(
        seedlotRepository,
        seedlotSourceRepository,
        geneticClassRepository,
        loggedUserService,
        seedlotCollectionMethodService,
        seedlotOwnerQuantityService,
        seedlotOrchardService,
        seedlotParentTreeService,
        seedlotParentTreeGeneticQualityService,
        seedlotGeneticWorthService,
        smpMixService,
        smpMixGeneticQualityService,
        seedlotParentTreeSmpMixService,
        seedlotStatusService,
        orchardService,
        seedlotSeedPlanZoneRepository,
        parentTreeService,
        tscAdminService,
        oracleApiProvider,
        seedlotFormValidationService,
        seedlotCollectionGeometryRepository,
        seedlotCollectionGeometryService,
        seedlotFormCollectionBclassMapper,
        seedlotFormStepMapper,
        saveSeedlotFormService,
        new FeatureFlagConfig(seedlotBclassEnabled),
        bclassAreaOfUseService,
        seedlotOverrideService);
  }

  @BeforeEach
  void setup() {
    seedlotService = buildService(true);
  }

  @Test
  @DisplayName("createSeedlotSuccessTest")
  void createSeedlotTest_happyPath_shouldSucceed() {
    when(seedlotRepository.findNextSeedlotNumber(anyInt(), anyInt())).thenReturn(63000);
    String incStatusCode = "INC";

    SeedlotStatusEntity incStatusEntity =
        new SeedlotStatusEntity(incStatusCode, "Incomplete", DATE_RANGE);
    when(seedlotStatusService.findById(incStatusCode)).thenReturn(Optional.of(incStatusEntity));

    SeedlotSourceEntity sourceEntity =
        new SeedlotSourceEntity("TPT", "Tested Parent Trees", DATE_RANGE, null);
    when(seedlotSourceRepository.findById("TPT")).thenReturn(Optional.of(sourceEntity));

    Seedlot seedlot = new Seedlot("63000");
    when(seedlotRepository.save(seedlot)).thenReturn(seedlot);

    when(loggedUserService.getLoggedUserId()).thenReturn("imaveryhappyuserid@idir");

    GeneticClassEntity classEntity = new GeneticClassEntity("A", "A class seedlot", DATE_RANGE);
    when(geneticClassRepository.findById("A")).thenReturn(Optional.of(classEntity));

    SeedlotStatusResponseDto response = seedlotService.createSeedlot(createSeedlotDto());

    Assertions.assertNotNull(response);
  }

  @Test
  @DisplayName("createSeedlotBClassTest")
  void createSeedlotTest_bClassSeedlot_shouldSucceed() {
    when(seedlotRepository.findNextSeedlotNumber(anyInt(), anyInt())).thenReturn(53000);
    String incStatusCode = "INC";
    SeedlotStatusEntity incStatusEntity =
        new SeedlotStatusEntity(incStatusCode, "Incomplete", DATE_RANGE);
    when(seedlotStatusService.findById(incStatusCode)).thenReturn(Optional.of(incStatusEntity));

    GeneticClassEntity classEntity = new GeneticClassEntity("B", "B class seedlot", DATE_RANGE);
    when(geneticClassRepository.findById("B")).thenReturn(Optional.of(classEntity));

    when(loggedUserService.getLoggedUserId()).thenReturn("testuser@idir");

    SeedlotCreateDto createDtoB =
        new SeedlotCreateDto(
            "00012797", "01", "user.lastname@domain.com", "FDI", null, true, true, 'B');

    SeedlotStatusResponseDto response = seedlotService.createSeedlot(createDtoB);
    Assertions.assertNotNull(response);
    Assertions.assertEquals("53001", response.seedlotNumber());

    ArgumentCaptor<Seedlot> savedSeedlot = ArgumentCaptor.forClass(Seedlot.class);
    verify(seedlotRepository).save(savedSeedlot.capture());
    Assertions.assertNull(savedSeedlot.getValue().getSeedlotSource());
    verify(seedlotSourceRepository, never()).findById(any());
  }

  @Test
  @DisplayName("createSeedlotBClassWhenFeatureDisabled")
  void createSeedlotTest_bClassFeatureDisabled_shouldThrowForbidden() {
    SeedlotService disabledService = buildService(false);
    SeedlotCreateDto createDtoB =
        new SeedlotCreateDto(
            "00012797", "01", "user.lastname@domain.com", "FDI", null, true, true, 'B');

    Assertions.assertThrows(
        FeatureDisabledException.class, () -> disabledService.createSeedlot(createDtoB));

    verify(seedlotRepository, never()).save(any());
  }

  @Test
  @DisplayName("createSeedlotAClassWhenBClassFeatureDisabled")
  void createSeedlotTest_aClassFeatureDisabled_shouldSucceed() {
    when(seedlotRepository.findNextSeedlotNumber(anyInt(), anyInt())).thenReturn(63000);

    SeedlotStatusEntity incStatusEntity =
        new SeedlotStatusEntity("INC", "Incomplete", DATE_RANGE);
    when(seedlotStatusService.findById("INC")).thenReturn(Optional.of(incStatusEntity));

    SeedlotSourceEntity sourceEntity =
        new SeedlotSourceEntity("TPT", "Tested Parent Trees", DATE_RANGE, null);
    when(seedlotSourceRepository.findById("TPT")).thenReturn(Optional.of(sourceEntity));

    when(loggedUserService.getLoggedUserId()).thenReturn("imaveryhappyuserid@idir");

    GeneticClassEntity classEntity = new GeneticClassEntity("A", "A class seedlot", DATE_RANGE);
    when(geneticClassRepository.findById("A")).thenReturn(Optional.of(classEntity));

    Assertions.assertNotNull(buildService(false).createSeedlot(createSeedlotDto()));
  }

  @Test
  @DisplayName("createSeedlotAClassWithoutSeedlotSourceCode")
  void createSeedlotTest_nullSourceClassA_shouldThrowException() {
    when(seedlotRepository.findNextSeedlotNumber(anyInt(), anyInt())).thenReturn(63000);

    String incStatusCode = "INC";

    SeedlotStatusEntity incStatusEntity =
        new SeedlotStatusEntity(incStatusCode, "Incomplete", DATE_RANGE);
    when(seedlotStatusService.findById(incStatusCode)).thenReturn(Optional.of(incStatusEntity));

    GeneticClassEntity classEntity = new GeneticClassEntity("A", "A class seedlot", DATE_RANGE);
    when(geneticClassRepository.findById("A")).thenReturn(Optional.of(classEntity));

    SeedlotCreateDto createDtoNoSource =
        new SeedlotCreateDto(
            "00012797", "01", "user.lastname@domain.com", "FDI", null, true, true, 'A');

    Assertions.assertThrows(
        InvalidSeedlotRequestException.class,
        () -> seedlotService.createSeedlot(createDtoNoSource));

    verify(seedlotRepository, never()).save(any());
  }

  @Test
  @DisplayName("createSeedlotAClassWithoutStatusEntity")
  void createSeedlotTest_noSeedlotStatus_shouldThrowException() {
    when(seedlotRepository.findNextSeedlotNumber(anyInt(), anyInt())).thenReturn(63000);

    when(seedlotStatusService.findById(any())).thenReturn(Optional.empty());

    Assertions.assertThrows(
        SeedlotStatusNotFoundException.class,
        () -> seedlotService.createSeedlot(createSeedlotDto()));
  }

  @Test
  @DisplayName("createSeedlotAClassWithoutGeneticClassEntity")
  void createSeedlotTest_noGeneticClass_shouldThrowException() {
    String incStatusCode = "INC";

    SeedlotStatusEntity incStatusEntity =
        new SeedlotStatusEntity(incStatusCode, "Incomplete", DATE_RANGE);
    when(seedlotStatusService.findById(incStatusCode)).thenReturn(Optional.of(incStatusEntity));

    when(geneticClassRepository.findById("A")).thenReturn(Optional.empty());

    Assertions.assertThrows(
        GeneticClassNotFoundException.class,
        () -> seedlotService.createSeedlot(createSeedlotDto()));
  }

  @Test
  @DisplayName("createSeedlotAClassWithoutSeedlotSourceEntity")
  void createSeedlotTest_noSeedlotSource_shouldThrowException() {
    when(seedlotRepository.findNextSeedlotNumber(anyInt(), anyInt())).thenReturn(63000);

    String incStatusCode = "INC";

    SeedlotStatusEntity incStatusEntity =
        new SeedlotStatusEntity(incStatusCode, "Incomplete", DATE_RANGE);
    when(seedlotStatusService.findById(incStatusCode)).thenReturn(Optional.of(incStatusEntity));

    GeneticClassEntity classEntity = new GeneticClassEntity("A", "A class seedlot", DATE_RANGE);
    when(geneticClassRepository.findById("A")).thenReturn(Optional.of(classEntity));

    when(seedlotSourceRepository.findById("TPT")).thenReturn(Optional.empty());

    Assertions.assertThrows(
        SeedlotSourceNotFoundException.class,
        () -> seedlotService.createSeedlot(createSeedlotDto()));
  }

  @Test
  @DisplayName("findSeedlotsByClientIdWithTwoSeedlots")
  void getClientSeedlots_findsTwoSeedlots_shouldSucceed() {
    String clientId = "00011223";

    List<Seedlot> testList = List.of(new Seedlot("63001"), new Seedlot("63002"));

    Page<Seedlot> pagedResult = new PageImpl<>(testList);

    when(seedlotRepository.findAllByApplicantClientNumber(anyString(), any()))
        .thenReturn(pagedResult);

    when(loggedUserService.getLoggedUserInfo()).thenReturn(Optional.of(UserInfo.createDevUser()));

    List<Seedlot> responseFromService =
        seedlotService.getSeedlotByClientId(clientId, 0, 10).get().getContent();

    Assertions.assertNotNull(responseFromService);
    Assertions.assertEquals(2, responseFromService.size());
    Assertions.assertEquals("63001", responseFromService.get(0).getId());
    Assertions.assertEquals("63002", responseFromService.get(1).getId());
  }

  @Test
  @DisplayName("findSeedlotsByClientIdNoSeedlots")
  void getUserSeedlots_noSeedlots_shouldSucceed() {
    String clientId = "00011223";

    Page<Seedlot> pagedResult = new PageImpl<>(List.of());
    when(seedlotRepository.findAllByApplicantClientNumber(anyString(), any()))
        .thenReturn(pagedResult);

    when(loggedUserService.getLoggedUserInfo()).thenReturn(Optional.of(UserInfo.createDevUser()));

    List<Seedlot> responseFromService =
        seedlotService.getSeedlotByClientId(clientId, 0, 10).get().getContent();

    Assertions.assertNotNull(responseFromService);
    Assertions.assertTrue(responseFromService.isEmpty());
  }

  @Test
  @DisplayName("findSeedlotsByClientIdNoPageSize")
  void getUserSeedlots_noPageSize_shouldSucceed() {
    String clientId = "00011223";

    Page<Seedlot> pagedResult = new PageImpl<>(List.of());
    when(seedlotRepository.findAllByApplicantClientNumber(anyString(), any()))
        .thenReturn(pagedResult);

    when(loggedUserService.getLoggedUserInfo()).thenReturn(Optional.of(UserInfo.createDevUser()));

    List<Seedlot> responseFromService =
        seedlotService.getSeedlotByClientId(clientId, 0, 0).get().getContent();

    Assertions.assertNotNull(responseFromService);
    Assertions.assertTrue(responseFromService.isEmpty());
  }

  @Test
  @DisplayName("findSeedlotsByUserClientIdForbidden")
  void getUserSeedlots_forbidden_shouldFail() {
    when(loggedUserService.getLoggedUserInfo()).thenReturn(Optional.of(UserInfo.createDevUser()));

    doThrow(ClientIdForbiddenException.class)
        .when(loggedUserService)
        .verifySeedlotAccessPrivilege(any());

    Assertions.assertThrows(
        ClientIdForbiddenException.class,
        () -> seedlotService.getSeedlotByClientId("1234", 0, 0));
  }

  @Test
  @DisplayName("findSingleSeedlotSuccessTest")
  void findSingleSeedlotSuccessTest() {
    String seedlotId = "0000000";
    Seedlot seedlotEntity = new Seedlot(seedlotId);

    when(seedlotRepository.findById(seedlotId)).thenReturn(Optional.of(seedlotEntity));

    GeneticClassEntity classEntity = new GeneticClassEntity("A", "A class seedlot", DATE_RANGE);
    SeedlotSeedPlanZoneEntity spzEntity =
        new SeedlotSeedPlanZoneEntity(seedlotEntity, "AA", classEntity, true, "Description");
    when(seedlotSeedPlanZoneRepository.findAllBySeedlot_id(seedlotId))
        .thenReturn(List.of(spzEntity));
    when(seedlotOrchardService.getPrimarySeedlotOrchard(seedlotId)).thenReturn(Optional.empty());
    BigDecimal defaultBv = BigDecimal.ZERO;

    SeedlotGeneticWorth seedlotGenWor =
        new SeedlotGeneticWorth(
            seedlotEntity,
            new GeneticWorthEntity("GVO", "", null, defaultBv),
            new AuditInformation("userId"));
    seedlotGenWor.setGeneticQualityValue(new BigDecimal("18"));
    seedlotGenWor.setTestedParentTreeContributionPercentage(new BigDecimal("88"));

    when(seedlotGeneticWorthService.getAllBySeedlotNumber(seedlotId))
        .thenReturn(List.of(seedlotGenWor));

    SeedlotDto responseFromService = seedlotService.getSingleSeedlotInfo(seedlotId);

    Assertions.assertNotNull(responseFromService);
    Assertions.assertEquals(seedlotEntity, responseFromService.getSeedlot());
    Assertions.assertNull(responseFromService.getPrimarySpu());
    Assertions.assertNotNull(responseFromService.getCalculatedValues());
    Assertions.assertEquals(1, responseFromService.getCalculatedValues().size());
    Assertions.assertEquals("GVO", responseFromService.getCalculatedValues().get(0).traitCode());
    Assertions.assertEquals(
        new BigDecimal("18"), responseFromService.getCalculatedValues().get(0).calculatedValue());
    Assertions.assertEquals(
        new BigDecimal("88"),
        responseFromService.getCalculatedValues().get(0).testedParentTreePerc());
  }

  @Test
  @DisplayName("findSingleSeedlotFailTest")
  void findSingleSeedlotFailTest() {
    String seedlotNumber = "123456";

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.empty());

    Exception exc =
        Assertions.assertThrows(
            SeedlotNotFoundException.class,
            () -> seedlotService.getSingleSeedlotInfo(seedlotNumber));

    Assertions.assertEquals(SEEDLOT_NOT_FOUND_STR, exc.getMessage());
  }

  @Test
  @DisplayName("Get Seedlot by ID with active spu not found test")
  void getSeedlotByIdWithActiveSpuNotFoundTest() {
    String seedlotId = "0000000";
    Seedlot seedlotEntity = new Seedlot(seedlotId);

    when(seedlotRepository.findById(seedlotId)).thenReturn(Optional.of(seedlotEntity));
    when(seedlotSeedPlanZoneRepository.findAllBySeedlot_id(seedlotId)).thenReturn(List.of());

    String orchardId = "405";
    SeedlotOrchard seedlotOrchard = new SeedlotOrchard(seedlotEntity, true, orchardId);

    when(seedlotOrchardService.getPrimarySeedlotOrchard(seedlotId))
        .thenReturn(Optional.of(seedlotOrchard));

    when(orchardService.findSpuIdByOrchard(orchardId)).thenReturn(Optional.empty());

    SeedlotDto responseFromService = seedlotService.getSingleSeedlotInfo(seedlotId);

    Assertions.assertNotNull(responseFromService);
    Assertions.assertEquals(seedlotEntity, responseFromService.getSeedlot());
    Assertions.assertNull(responseFromService.getPrimarySpu());
  }

  @Test
  @DisplayName("Get Seedlot by ID with error from get spu from Oracle test.")
  void getSeedlotByIdWithErrorFromOracleSpu() {
    String seedlotId = "0000000";
    Seedlot seedlotEntity = new Seedlot(seedlotId);

    when(seedlotRepository.findById(seedlotId)).thenReturn(Optional.of(seedlotEntity));
    when(seedlotSeedPlanZoneRepository.findAllBySeedlot_id(seedlotId)).thenReturn(List.of());

    String orchardId = "405";
    SeedlotOrchard seedlotOrchard = new SeedlotOrchard(seedlotEntity, true, orchardId);

    when(seedlotOrchardService.getPrimarySeedlotOrchard(seedlotId))
        .thenReturn(Optional.of(seedlotOrchard));

    int spuId = 7;
    ActiveOrchardSpuEntity activeOrchardSpuEntity =
        new ActiveOrchardSpuEntity(orchardId, spuId, true, false, false);

    when(orchardService.findSpuIdByOrchard(orchardId))
        .thenReturn(Optional.of(activeOrchardSpuEntity));

    when(oracleApiProvider.getSpuById(spuId)).thenReturn(Optional.empty());

    SeedlotDto responseFromService = seedlotService.getSingleSeedlotInfo(seedlotId);

    Assertions.assertNotNull(responseFromService);
    Assertions.assertEquals(seedlotEntity, responseFromService.getSeedlot());
    Assertions.assertNull(responseFromService.getPrimarySpu());
  }

  @Test
  @DisplayName("A-Class Seedlot Form success test")
  void findAclassSeedlotFormFullDataSuccessTest() {
    String seedlotNumber = "0000000";
    String ownerNumber = "1234";
    String ownerLoc = "01";
    String methodOfPayment = "TEST";
    Seedlot seedlotEntity = new Seedlot(seedlotNumber);
    Integer parentTreeId = 4023;

    AuditInformation audit = new AuditInformation("userId");
    when(loggedUserService.createAuditCurrentUser()).thenReturn(audit);

    SeedlotFormParentTreeSmpDto parentTreeDto = createParentTreeDto(parentTreeId);

    SeedlotParentTree spt =
        new SeedlotParentTree(
            seedlotEntity,
            parentTreeDto.parentTreeId(),
            parentTreeDto.parentTreeNumber(),
            parentTreeDto.coneCount(),
            parentTreeDto.pollenCount(),
            audit);

    ParentTreeGeneticQualityDto sptgqDto = createParentTreeGenQuaDto();

    SeedlotParentTreeGeneticQuality sptgq =
        new SeedlotParentTreeGeneticQuality(
            spt,
            sptgqDto.geneticTypeCode(),
            new GeneticWorthEntity(sptgqDto.geneticWorthCode(), "", null, BigDecimal.ZERO),
            sptgqDto.geneticQualityValue(),
            audit);

    final List<SeedlotParentTreeGeneticQuality> genQualityData = List.of(sptgq);

    SmpMix smpMix =
        new SmpMix(
            seedlotEntity,
            parentTreeId,
            parentTreeDto.parentTreeNumber(),
            parentTreeDto.amountOfMaterial(),
            parentTreeDto.proportion(),
            audit,
            0);

    final List<SmpMix> smpMixsData = List.of(smpMix);

    SeedlotParentTreeSmpMix sptSmpMix =
        new SeedlotParentTreeSmpMix(
            spt,
            sptgqDto.geneticTypeCode(),
            new GeneticWorthEntity(sptgqDto.geneticWorthCode(), "", null, BigDecimal.ZERO),
            sptgqDto.geneticQualityValue(),
            audit);

    final List<SeedlotParentTreeSmpMix> parentTreeSmpMixData = List.of(sptSmpMix);

    SeedlotGeneticWorth seedlotGenWor =
        new SeedlotGeneticWorth(
            seedlotEntity,
            new GeneticWorthEntity(sptgqDto.geneticWorthCode(), "", null, BigDecimal.ZERO),
            audit);

    final List<SeedlotGeneticWorth> genWorthData = List.of(seedlotGenWor);

    final List<SeedlotCollectionMethod> collectionMethods =
        List.of(new SeedlotCollectionMethod(seedlotEntity, new ConeCollectionMethodEntity()));

    MethodOfPaymentEntity mope = new MethodOfPaymentEntity(methodOfPayment, "", null);
    SeedlotOwnerQuantity seedlotOwners =
        new SeedlotOwnerQuantity(seedlotEntity, ownerNumber, ownerLoc, mope);
    BigDecimal originalPercentOwned = new BigDecimal(100);
    seedlotOwners.setOriginalPercentageOwned(originalPercentOwned);
    seedlotOwners.setMethodOfPayment(mope);

    String orchardId = "100";

    List<SeedlotOrchard> seedlotOrchards =
        List.of(new SeedlotOrchard(seedlotEntity, true, orchardId));

    List<SeedlotParentTree> parentTreeData = List.of(spt);

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(seedlotEntity));
    when(seedlotParentTreeService.getAllSeedlotParentTree(seedlotNumber))
        .thenReturn(parentTreeData);
    when(seedlotParentTreeGeneticQualityService.getAllBySeedlotNumber(seedlotNumber))
        .thenReturn(genQualityData);
    when(smpMixService.getAllBySeedlotNumber(seedlotNumber)).thenReturn(smpMixsData);
    when(seedlotParentTreeSmpMixService.getAllBySeedlotNumber(seedlotNumber))
        .thenReturn(parentTreeSmpMixData);
    when(seedlotGeneticWorthService.getAllBySeedlotNumber(seedlotNumber)).thenReturn(genWorthData);

    when(seedlotCollectionMethodService.getAllSeedlotCollectionMethodsBySeedlot(seedlotNumber))
        .thenReturn(
            collectionMethods.stream()
                .map(col -> col.getConeCollectionMethod().getConeCollectionMethodCode())
                .collect(Collectors.toList()));

    when(seedlotOwnerQuantityService.findAllBySeedlot(seedlotNumber))
        .thenReturn(List.of(seedlotOwners));
    when(seedlotOrchardService.getAllSeedlotOrchardBySeedlotNumber(seedlotNumber))
        .thenReturn(seedlotOrchards);

    SeedlotAclassFormDto responseFromService =
        seedlotService.getAclassSeedlotFormInfo(seedlotNumber);

    List<SeedlotFormParentTreeSmpDto> sptDto =
        List.of(
            new SeedlotFormParentTreeSmpDto(
                seedlotNumber,
                parentTreeId,
                parentTreeDto.parentTreeNumber(),
                parentTreeDto.coneCount(),
                parentTreeDto.pollenCount(),
                null,
                null,
                null,
                null,
                List.of(sptgqDto)));
    List<SeedlotFormParentTreeSmpDto> sptSmpMixDto =
        List.of(
            new SeedlotFormParentTreeSmpDto(
                seedlotNumber,
                parentTreeId,
                parentTreeDto.parentTreeNumber(),
                null,
                null,
                null,
                null,
                parentTreeDto.amountOfMaterial(),
                parentTreeDto.proportion(),
                List.of(sptgqDto)));

    SeedlotFormSubmissionDto seedlotFormFields =
        new SeedlotFormSubmissionDto(
            new SeedlotFormCollectionDto(
                null, null, null, null, null, null, null, null, List.of(0)),
            List.of(
                new SeedlotFormOwnershipDto(
                    ownerNumber,
                    ownerLoc,
                    originalPercentOwned,
                    null,
                    null,
                    methodOfPayment,
                    null)),
            new SeedlotFormInterimDto(null, null, null, null, null, null),
            new SeedlotFormOrchardDto(
                orchardId, null, null, null, null, null, null, null, null, null),
            sptDto,
            sptSmpMixDto,
            new SeedlotFormSmpParentOutsideDto(null),
            new SeedlotFormExtractionDto(null, null, null, null, null, null, null, null),
            List.of(),
            null,
            List.of(),
            null,
            null);

    Assertions.assertNotNull(responseFromService);
    Assertions.assertEquals(responseFromService.seedlotData(), seedlotFormFields);
    Assertions.assertEquals(
        responseFromService.calculatedValues(),
        List.of(
            new GeneticWorthTraitsDto(
                seedlotGenWor.getGeneticWorthCode(),
                null,
                seedlotGenWor.getGeneticQualityValue(),
                seedlotGenWor.getTestedParentTreeContributionPercentage())));
  }

  @Test
  @DisplayName("findSingleSeedlotFullDataFailTest")
  void findSingleSeedlotFullDataFailTest() {
    String seedlotNumber = "123456";

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.empty());

    Exception exc =
        Assertions.assertThrows(
            SeedlotNotFoundException.class,
            () -> seedlotService.getAclassSeedlotFormInfo(seedlotNumber));

    Assertions.assertEquals(SEEDLOT_NOT_FOUND_STR, exc.getMessage());
  }

  @Test
  @DisplayName("patchSeedlotFailByIdTest")
  void patchSeedlotFailByIdTest() {
    String seedlotNumber = "123456";

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.empty());

    SeedlotApplicationPatchDto testDto =
        new SeedlotApplicationPatchDto("groot@wood.com", "CUS", false, false, 0);

    Assertions.assertThrows(
        SeedlotNotFoundException.class,
        () -> seedlotService.patchApplicantInfo(seedlotNumber, testDto));
  }

  @Test
  @DisplayName("patchSeedlotFailBySourceTest")
  void patchSeedlotFailBySourceTest() {
    String seedlotNumber = "123456";

    SeedlotApplicationPatchDto testDto =
        new SeedlotApplicationPatchDto("groot@wood.com", "PlanetX", false, false, 0);

    when(seedlotRepository.findById(seedlotNumber))
        .thenReturn(Optional.of(new Seedlot(seedlotNumber)));

    when(seedlotSourceRepository.findById(testDto.seedlotSourceCode()))
        .thenReturn(Optional.empty());

    Assertions.assertThrows(
        SeedlotSourceNotFoundException.class,
        () -> seedlotService.patchApplicantInfo(seedlotNumber, testDto));
  }

  @Test
  @DisplayName("Patch applicant info conflict should fail")
  void patchApplicantInfo_conflict_shouldFail() {
    String seedlotNumber = "123456";

    when(seedlotRepository.findById(seedlotNumber))
        .thenReturn(Optional.of(new Seedlot(seedlotNumber)));

    SeedlotApplicationPatchDto testDto =
        new SeedlotApplicationPatchDto("groot@wood.com", "PlanetX", false, false, 46);

    Assertions.assertThrows(
        SeedlotConflictDataException.class,
        () -> seedlotService.patchApplicantInfo(seedlotNumber, testDto));
  }

  @Test
  @DisplayName("patchSeedlotSuccessTest")
  void patchSeedlotSuccessTest() {
    String seedlotNumber = "123456";

    SeedlotApplicationPatchDto testDto =
        new SeedlotApplicationPatchDto("groot@wood.com", "CUS", true, false, 0);

    Seedlot testSeedlot = new Seedlot(seedlotNumber);

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(testSeedlot));

    when(seedlotSourceRepository.findById(testDto.seedlotSourceCode()))
        .thenReturn(Optional.of(new SeedlotSourceEntity("CUS", "custom", DATE_RANGE, false)));

    // Returns the seedlot that's about to be saved os we can compare the object.
    when(seedlotRepository.save(any())).thenAnswer(i -> i.getArguments()[0]);

    Seedlot patchedSeedlot = seedlotService.patchApplicantInfo(seedlotNumber, testDto);

    assertEquals(testDto.applicantEmailAddress(), patchedSeedlot.getApplicantEmailAddress());
    assertEquals(
        testDto.seedlotSourceCode(), patchedSeedlot.getSeedlotSource().getSeedlotSourceCode());
    assertEquals(testDto.toBeRegistrdInd(), patchedSeedlot.getIntendedForCrownLand());
    assertEquals(testDto.bcSourceInd(), patchedSeedlot.getSourceInBc());
  }

  @Test
  @DisplayName("Patch applicant info with a null source on a class B seedlot should succeed")
  void patchApplicantInfo_nullSourceClassB_shouldSucceed() {
    String seedlotNumber = "123456";
    SeedlotSourceEntity existingSource =
        new SeedlotSourceEntity("TPT", "tested parent trees", DATE_RANGE, true);

    Seedlot testSeedlot = new Seedlot(seedlotNumber);
    testSeedlot.setGeneticClass(new GeneticClassEntity("B", "B class", DATE_RANGE));
    testSeedlot.setSeedlotSource(existingSource);

    SeedlotApplicationPatchDto testDto =
        new SeedlotApplicationPatchDto("groot@wood.com", null, true, false, 0);

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(testSeedlot));
    when(seedlotRepository.save(any())).thenAnswer(i -> i.getArguments()[0]);

    Seedlot patchedSeedlot = seedlotService.patchApplicantInfo(seedlotNumber, testDto);

    assertEquals(testDto.applicantEmailAddress(), patchedSeedlot.getApplicantEmailAddress());
    assertEquals("TPT", patchedSeedlot.getSeedlotSource().getSeedlotSourceCode());
    verify(seedlotSourceRepository, never()).findById(any());
  }

  @Test
  @DisplayName("Patch applicant info on a class B seedlot is blocked while B-class is turned off")
  void patchApplicantInfo_featureOffClassB_shouldFail() {
    String seedlotNumber = "123456";
    Seedlot testSeedlot = new Seedlot(seedlotNumber);
    testSeedlot.setGeneticClass(new GeneticClassEntity("B", "B class", DATE_RANGE));

    SeedlotApplicationPatchDto testDto =
        new SeedlotApplicationPatchDto("groot@wood.com", null, true, false, 0);

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(testSeedlot));

    SeedlotService disabledService = buildService(false);
    Assertions.assertThrows(
        FeatureDisabledException.class,
        () -> disabledService.patchApplicantInfo(seedlotNumber, testDto));
    verify(seedlotRepository, never()).save(any());
  }

  @Test
  @DisplayName("Patch applicant info with a null source on a class A seedlot should fail")
  void patchApplicantInfo_nullSourceClassA_shouldFail() {
    String seedlotNumber = "123456";

    Seedlot testSeedlot = new Seedlot(seedlotNumber);
    testSeedlot.setGeneticClass(new GeneticClassEntity("A", "A class", DATE_RANGE));

    SeedlotApplicationPatchDto testDto =
        new SeedlotApplicationPatchDto("groot@wood.com", null, true, false, 0);

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(testSeedlot));

    Assertions.assertThrows(
        InvalidSeedlotRequestException.class,
        () -> seedlotService.patchApplicantInfo(seedlotNumber, testDto));

    verify(seedlotRepository, never()).save(any());
  }

  @Test
  @DisplayName("Update seedlot with form tsc admin happy path should succeed")
  void updateSeedlotWithForm_tscAdmin_happyPath_shouldSucceed() {
    String statusOnSuccess = "SUB";
    SeedlotStatusEntity seedlotStatusEntity =
        new SeedlotStatusEntity(
            statusOnSuccess,
            "Submitted",
            new EffectiveDateRange(LocalDate.now().minusDays(1L), LocalDate.now()));

    String seedlotNumber = "63636";
    Seedlot seedlot = new Seedlot(seedlotNumber);
    seedlot.setSeedlotStatus(seedlotStatusEntity);
    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(seedlot));

    SeedlotFormCollectionDto collectionDto = mock(SeedlotFormCollectionDto.class);

    // Steps 1 to 4
    doNothing()
        .when(seedlotCollectionMethodService)
        .saveSeedlotFormStep1(seedlot, collectionDto, true);

    SeedlotFormOwnershipDto ownershipDto = mock(SeedlotFormOwnershipDto.class);
    when(seedlotOwnerQuantityService.saveSeedlotFormStep2(seedlot, List.of(ownershipDto), true))
        .thenReturn(List.of());

    SeedlotFormInterimDto formStep3 = mock(SeedlotFormInterimDto.class);
    when(formStep3.intermFacilityCode()).thenReturn("A");

    SeedlotFormOrchardDto formOrchardDto =
        new SeedlotFormOrchardDto("405", null, null, null, null, false, false, 0, null, null);

    doNothing().when(seedlotOrchardService).saveSeedlotFormStep4(seedlot, formOrchardDto, true);

    //  Step 5
    SeedlotFormParentTreeSmpDto parentTreeSmpDto = mock(SeedlotFormParentTreeSmpDto.class);
    when(seedlotParentTreeService.saveSeedlotFormStep5(seedlot, List.of(parentTreeSmpDto), true))
        .thenReturn(List.of());
    doNothing().when(seedlotParentTreeGeneticQualityService).saveSeedlotFormStep5(any(), any());

    when(smpMixService.saveSeedlotFormStep5(any(), any())).thenReturn(List.of());
    doNothing().when(smpMixGeneticQualityService).saveSeedlotFormStep5(any(), any());
    doNothing()
        .when(seedlotParentTreeSmpMixService)
        .saveSeedlotFormStep5(seedlot, List.of(parentTreeSmpDto), true);

    // setBecValues
    OrchardDto orchardDto = mock(OrchardDto.class);
    when(oracleApiProvider.findOrchardById(anyString())).thenReturn(Optional.of(orchardDto));
    when(orchardService.findSpuIdByOrchard(anyString()))
        .thenReturn(Optional.of(mock(ActiveOrchardSpuEntity.class)));

    // tscAdminService
    doNothing().when(tscAdminService).overrideElevLatLongMinMax(any(), any());
    doNothing().when(tscAdminService).overrideAreaOfUse(any(), any());
    doNothing().when(tscAdminService).overrideSeedlotCollElevLatLong(any(), any());
    when(seedlotGeneticWorthService.overrideSeedlotGenWorth(any(), any())).thenReturn(List.of());

    // setSeedlotStatus
    when(seedlotStatusService.getValidSeedlotStatus(statusOnSuccess))
        .thenReturn(Optional.of(seedlotStatusEntity));

    when(seedlotSourceRepository.findById(anyString()))
        .thenReturn(Optional.of(mock(SeedlotSourceEntity.class)));

    // saving
    when(seedlotRepository.save(any())).thenReturn(seedlot);

    SeedlotFormInterimDto formInterimDto = mock(SeedlotFormInterimDto.class);

    SeedlotApplicationPatchDto applicationPatchDto =
        new SeedlotApplicationPatchDto("email@bcgov.ca", "A", true, true, 0);

    SeedlotFormSubmissionDto form =
        new SeedlotFormSubmissionDto(
            mock(SeedlotFormCollectionDto.class), // SeedlotFormCollectionDto
            List.of(mock(SeedlotFormOwnershipDto.class)), // List<SeedlotFormOwnershipDto>
            formInterimDto, // SeedlotFormInterimDto
            formOrchardDto, // SeedlotFormOrchardDto
            List.of(mock(SeedlotFormParentTreeSmpDto.class)), // List<SeedlotFormParentTreeSmpDto>
            List.of(mock(SeedlotFormParentTreeSmpDto.class)), // List<SeedlotFormParentTreeSmpDto>
            mock(SeedlotFormSmpParentOutsideDto.class),
            mock(SeedlotFormExtractionDto.class), // SeedlotFormExtractionDto
            List.of(mock(SeedlotReviewSeedPlanZoneDto.class)), // List<SeedlotReviewSeedPlanZoneDto>
            mock(SeedlotReviewElevationLatLongDto.class), // SeedlotReviewElevationLatLongDto
            List.of(mock(GeneticWorthTraitsDto.class)), // List<GeneticWorthTraitsDto>
            mock(SeedlotReviewGeoInformationDto.class),
            applicationPatchDto); // SeedlotReviewGeoInformationDto

    boolean isTscAdmin = true;

    SeedlotStatusResponseDto responseDto =
        seedlotService.updateSeedlotWithForm(
            seedlotNumber, form, isTscAdmin, false, statusOnSuccess);

    Assertions.assertEquals(seedlotNumber, responseDto.seedlotNumber());
    Assertions.assertEquals(statusOnSuccess, responseDto.seedlotStatusCode());

    verify(tscAdminService, times(1)).overrideElevLatLongMinMax(any(), any());
    verify(tscAdminService, times(1)).overrideAreaOfUse(any(), any());
    verify(tscAdminService, times(1)).overrideSeedlotCollElevLatLong(any(), any());
    verify(seedlotGeneticWorthService, times(1)).overrideSeedlotGenWorth(any(), any());

    // Review/override path (isFromRegularForm=false) must NOT trigger form validation.
    verify(seedlotFormValidationService, never()).validateSeedlotForm(any(), any());
  }

  @Test
  @DisplayName(
      "No DB mutation when validation fails: seedlotRepository.save and step services"
          + " are never called")
  void updateSeedlotWithForm_invalidForm_doesNotPersist() {
    String statusCode = "PND";
    SeedlotStatusEntity seedlotStatusEntity =
        new SeedlotStatusEntity(
            statusCode,
            "Pending",
            new EffectiveDateRange(LocalDate.now().minusDays(1L), LocalDate.now()));

    String seedlotNumber = "63636";
    Seedlot seedlot = new Seedlot(seedlotNumber);
    seedlot.setSeedlotStatus(seedlotStatusEntity);
    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(seedlot));

    // Stub validation to throw, simulating a form that fails validation
    doThrow(
            new SeedlotSubmissionValidationException(
                List.of(new SeedlotValidationError("x", "bad"))))
        .when(seedlotFormValidationService)
        .validateSeedlotForm(any(), any());

    SeedlotFormOrchardDto formOrchardDto =
        new SeedlotFormOrchardDto("405", null, null, null, null, false, false, 0, null, null);

    SeedlotFormSubmissionDto form =
        new SeedlotFormSubmissionDto(
            mock(SeedlotFormCollectionDto.class),
            List.of(mock(SeedlotFormOwnershipDto.class)),
            mock(SeedlotFormInterimDto.class),
            formOrchardDto,
            List.of(mock(SeedlotFormParentTreeSmpDto.class)),
            List.of(mock(SeedlotFormParentTreeSmpDto.class)),
            mock(SeedlotFormSmpParentOutsideDto.class),
            mock(SeedlotFormExtractionDto.class),
            List.of(mock(SeedlotReviewSeedPlanZoneDto.class)),
            mock(SeedlotReviewElevationLatLongDto.class),
            List.of(mock(GeneticWorthTraitsDto.class)),
            mock(SeedlotReviewGeoInformationDto.class),
            null);

    // The call must throw SeedlotSubmissionValidationException
    Assertions.assertThrows(
        SeedlotSubmissionValidationException.class,
        () -> seedlotService.updateSeedlotWithForm(seedlotNumber, form, false, true, "SUB"));

    // CRITICAL: repository save must never be called
    verify(seedlotRepository, never()).save(any());

    // CRITICAL: step-1 service must never be called (proves mutations were blocked)
    verify(seedlotCollectionMethodService, never())
        .saveSeedlotFormStep1(any(), any(), anyBoolean());

    // CRITICAL: step-2 service must never be called (proves mutations were blocked)
    verify(seedlotOwnerQuantityService, never()).saveSeedlotFormStep2(any(), any(), anyBoolean());
  }

  /**
   * Sets up the minimum Mockito stubs required for getAclassSeedlotFormInfo to reach the
   * buildMeanGeom* methods without failing on earlier service calls.
   */
  private void setupAclassFormMinMocks(
      String seedlotNumber, Seedlot seedlotEntity, List<SmpMix> smpMixList) {
    AuditInformation audit = new AuditInformation("userId");
    when(loggedUserService.createAuditCurrentUser()).thenReturn(audit);

    Integer parentTreeId = 4023;
    SeedlotFormParentTreeSmpDto parentTreeDto = createParentTreeDto(parentTreeId);
    ParentTreeGeneticQualityDto sptgqDto = createParentTreeGenQuaDto();

    SeedlotParentTree spt =
        new SeedlotParentTree(
            seedlotEntity,
            parentTreeDto.parentTreeId(),
            parentTreeDto.parentTreeNumber(),
            parentTreeDto.coneCount(),
            parentTreeDto.pollenCount(),
            audit);
    SeedlotParentTreeGeneticQuality sptgq =
        new SeedlotParentTreeGeneticQuality(
            spt,
            sptgqDto.geneticTypeCode(),
            new GeneticWorthEntity(sptgqDto.geneticWorthCode(), "", null, BigDecimal.ZERO),
            sptgqDto.geneticQualityValue(),
            audit);
    SeedlotGeneticWorth seedlotGenWor =
        new SeedlotGeneticWorth(
            seedlotEntity,
            new GeneticWorthEntity(sptgqDto.geneticWorthCode(), "", null, BigDecimal.ZERO),
            audit);

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(seedlotEntity));
    when(seedlotParentTreeService.getAllSeedlotParentTree(seedlotNumber)).thenReturn(List.of(spt));
    when(seedlotParentTreeGeneticQualityService.getAllBySeedlotNumber(seedlotNumber))
        .thenReturn(List.of(sptgq));
    when(smpMixService.getAllBySeedlotNumber(seedlotNumber)).thenReturn(smpMixList);
    when(seedlotParentTreeSmpMixService.getAllBySeedlotNumber(seedlotNumber))
        .thenReturn(List.of());
    when(seedlotGeneticWorthService.getAllBySeedlotNumber(seedlotNumber))
        .thenReturn(List.of(seedlotGenWor));
    when(seedlotCollectionMethodService.getAllSeedlotCollectionMethodsBySeedlot(seedlotNumber))
        .thenReturn(List.of());
    when(seedlotOwnerQuantityService.findAllBySeedlot(seedlotNumber)).thenReturn(List.of());
    when(seedlotOrchardService.getAllSeedlotOrchardBySeedlotNumber(seedlotNumber))
        .thenReturn(List.of());
  }

  @Test
  @DisplayName("getAclassSeedlotFormInfo with collection coords returns meanGeomSeedlot")
  void getAclassSeedlotFormInfo_withCollectionCoords_returnsMeanGeomSeedlot() {
    String seedlotNumber = "0000011";
    Seedlot seedlotEntity = new Seedlot(seedlotNumber);
    seedlotEntity.setCollectionLatitudeDeg(49);
    seedlotEntity.setCollectionLatitudeMin(30);
    seedlotEntity.setCollectionLongitudeDeg(124);
    seedlotEntity.setCollectionLongitudeMin(15);
    seedlotEntity.setCollectionElevation(800);

    setupAclassFormMinMocks(seedlotNumber, seedlotEntity, List.of());

    SeedlotAclassFormDto result = seedlotService.getAclassSeedlotFormInfo(seedlotNumber);

    Assertions.assertNotNull(result.meanGeomSeedlot());
    Assertions.assertEquals(49, result.meanGeomSeedlot().getMeanLatitudeDegree());
    Assertions.assertEquals(30, result.meanGeomSeedlot().getMeanLatitudeMinute());
    Assertions.assertEquals(124, result.meanGeomSeedlot().getMeanLongitudeDegree());
    Assertions.assertEquals(15, result.meanGeomSeedlot().getMeanLongitudeMinute());
    Assertions.assertEquals(800, result.meanGeomSeedlot().getMeanElevation());
    Assertions.assertNull(result.meanGeomSeedlot().getMeanLatitude());
    Assertions.assertNull(result.meanGeomSeedlot().getMeanLongitude());
  }

  @Test
  @DisplayName("getAclassSeedlotFormInfo recomputes meanGeomSeedlot from parent tree data")
  void getAclassSeedlotFormInfo_recomputesMeanGeomSeedlot() {
    String seedlotNumber = "0000017";
    Seedlot seedlotEntity = new Seedlot(seedlotNumber);
    // Stored collection coords that must be overridden by the recomputed orchard mean.
    seedlotEntity.setCollectionLatitudeDeg(49);
    seedlotEntity.setCollectionLongitudeDeg(124);

    GeospatialRespondDto recomputed =
        new GeospatialRespondDto(50, 8, 0, 118, 46, 0, null, null, 1090);
    when(parentTreeService.calcSeedlotMeanGeospatial(any())).thenReturn(recomputed);

    setupAclassFormMinMocks(seedlotNumber, seedlotEntity, List.of());

    SeedlotAclassFormDto result = seedlotService.getAclassSeedlotFormInfo(seedlotNumber);

    Assertions.assertNotNull(result.meanGeomSeedlot());
    Assertions.assertEquals(50, result.meanGeomSeedlot().getMeanLatitudeDegree());
    Assertions.assertEquals(8, result.meanGeomSeedlot().getMeanLatitudeMinute());
    Assertions.assertEquals(118, result.meanGeomSeedlot().getMeanLongitudeDegree());
    Assertions.assertEquals(46, result.meanGeomSeedlot().getMeanLongitudeMinute());
    Assertions.assertEquals(1090, result.meanGeomSeedlot().getMeanElevation());
  }

  @Test
  @DisplayName("getAclassSeedlotFormInfo with null latitude degree returns null meanGeomSeedlot")
  void getAclassSeedlotFormInfo_withNullLatDeg_returnsNullMeanGeomSeedlot() {
    String seedlotNumber = "0000012";
    Seedlot seedlotEntity = new Seedlot(seedlotNumber);
    // collectionLatitudeDeg stays null
    seedlotEntity.setCollectionLongitudeDeg(124);

    setupAclassFormMinMocks(seedlotNumber, seedlotEntity, List.of());

    SeedlotAclassFormDto result = seedlotService.getAclassSeedlotFormInfo(seedlotNumber);

    Assertions.assertNull(result.meanGeomSeedlot());
  }

  @Test
  @DisplayName("getAclassSeedlotFormInfo with null longitude degree returns null meanGeomSeedlot")
  void getAclassSeedlotFormInfo_withNullLonDeg_returnsNullMeanGeomSeedlot() {
    String seedlotNumber = "0000013";
    Seedlot seedlotEntity = new Seedlot(seedlotNumber);
    seedlotEntity.setCollectionLatitudeDeg(49);
    // collectionLongitudeDeg stays null

    setupAclassFormMinMocks(seedlotNumber, seedlotEntity, List.of());

    SeedlotAclassFormDto result = seedlotService.getAclassSeedlotFormInfo(seedlotNumber);

    Assertions.assertNull(result.meanGeomSeedlot());
  }

  @Test
  @DisplayName("getAclassSeedlotFormInfo with empty smpMix list returns null meanGeomSmpMix")
  void getAclassSeedlotFormInfo_withEmptySmpMix_returnsNullMeanGeomSmpMix() {
    String seedlotNumber = "0000014";
    Seedlot seedlotEntity = new Seedlot(seedlotNumber);

    setupAclassFormMinMocks(seedlotNumber, seedlotEntity, List.of());

    SeedlotAclassFormDto result = seedlotService.getAclassSeedlotFormInfo(seedlotNumber);

    Assertions.assertNull(result.meanGeomSmpMix());
  }

  @Test
  @DisplayName("getAclassSeedlotFormInfo with smpMix Oracle success returns meanGeomSmpMix")
  void getAclassSeedlotFormInfo_withSmpMix_oracleSuccess_returnsMeanGeomSmpMix() {
    String seedlotNumber = "0000015";
    Seedlot seedlotEntity = new Seedlot(seedlotNumber);
    AuditInformation audit = new AuditInformation("userId");

    SmpMix smpMix =
        new SmpMix(seedlotEntity, 4023, "87", 50, new BigDecimal("0.5"), audit, 0);

    GeospatialRespondDto expectedGeom =
        new GeospatialRespondDto(50, 0, 0, 125, 0, 0, null, null, 900);
    when(parentTreeService.calcMeanGeospatial(any())).thenReturn(expectedGeom);

    setupAclassFormMinMocks(seedlotNumber, seedlotEntity, List.of(smpMix));

    SeedlotAclassFormDto result = seedlotService.getAclassSeedlotFormInfo(seedlotNumber);

    Assertions.assertNotNull(result.meanGeomSmpMix());
    Assertions.assertEquals(50, result.meanGeomSmpMix().getMeanLatitudeDegree());
    Assertions.assertEquals(125, result.meanGeomSmpMix().getMeanLongitudeDegree());
    Assertions.assertEquals(900, result.meanGeomSmpMix().getMeanElevation());
  }

  @Test
  @DisplayName("getAclassSeedlotFormInfo with smpMix and Oracle throws returns null meanGeomSmpMix")
  void getAclassSeedlotFormInfo_withSmpMix_oracleThrows_returnsNullMeanGeomSmpMix() {
    String seedlotNumber = "0000016";
    Seedlot seedlotEntity = new Seedlot(seedlotNumber);
    AuditInformation audit = new AuditInformation("userId");

    SmpMix smpMix =
        new SmpMix(seedlotEntity, 4023, "87", 50, new BigDecimal("0.5"), audit, 0);

    when(parentTreeService.calcMeanGeospatial(any())).thenThrow(new PtGeoDataNotFoundException());

    setupAclassFormMinMocks(seedlotNumber, seedlotEntity, List.of(smpMix));

    SeedlotAclassFormDto result = seedlotService.getAclassSeedlotFormInfo(seedlotNumber);

    Assertions.assertNotNull(result);
    Assertions.assertNull(result.meanGeomSmpMix());
  }

  @Test
  @DisplayName("getBclassSeedlotFormInfo succeeds with empty child data")
  void getBclassSeedlotFormInfo_shouldSucceed() {
    String seedlotNumber = "53001";
    Seedlot seedlot = new Seedlot(seedlotNumber);
    seedlot.setApplicantClientNumber(UserInfo.getDevClientNumber());

    SeedlotFormCollectionDtoClassB collectionDto =
        mock(SeedlotFormCollectionDtoClassB.class);

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(seedlot));
    when(seedlotCollectionGeometryRepository.findBySeedlotNumber(seedlotNumber))
        .thenReturn(Optional.empty());
    when(seedlotCollectionMethodService.getAllSeedlotCollectionMethodsBySeedlot(seedlotNumber))
        .thenReturn(List.of(1));
    when(seedlotFormCollectionBclassMapper.toDto(seedlot, null, List.of(1)))
        .thenReturn(collectionDto);
    when(seedlotOwnerQuantityService.findAllBySeedlot(seedlotNumber)).thenReturn(List.of());
    when(seedlotSeedPlanZoneRepository.findAllBySeedlot_id(seedlotNumber)).thenReturn(List.of());
    when(seedlotGeneticWorthService.getAllBySeedlotNumber(seedlotNumber)).thenReturn(List.of());
    List<SeedlotOverrideDto> overrides =
        List.of(new SeedlotOverrideDto("BEC", "BEC Data Override", "Spans two zones"));
    when(seedlotOverrideService.getOverrides(seedlotNumber)).thenReturn(overrides);

    SeedlotBclassFormDto result = seedlotService.getBclassSeedlotFormInfo(seedlotNumber);

    Assertions.assertNotNull(result);
    Assertions.assertEquals(collectionDto, result.collectionStep());
    Assertions.assertTrue(result.ownershipStep().isEmpty());
    Assertions.assertNull(result.collectionGeometry());
    Assertions.assertEquals(overrides, result.overrides());
  }

  @Test
  @DisplayName("getBclassSeedlotFormInfo missing seedlot throws")
  void getBclassSeedlotFormInfo_notFound_shouldThrow() {
    when(seedlotRepository.findById("53099")).thenReturn(Optional.empty());
    Assertions.assertThrows(
        SeedlotNotFoundException.class, () -> seedlotService.getBclassSeedlotFormInfo("53099"));
  }

  @Test
  @DisplayName("getSingleSeedlotInfo for B-class fills bclassDetail")
  void getSingleSeedlotInfo_bclass_fillsDetail() {
    String seedlotNumber = "53001";
    Seedlot seedlot = new Seedlot(seedlotNumber);
    seedlot.setApplicantClientNumber(UserInfo.getDevClientNumber());
    seedlot.setGeneticClass(new GeneticClassEntity("B", "B class", DATE_RANGE));
    seedlot.setProvenanceId(42);

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(seedlot));
    doNothing().when(loggedUserService).verifySeedlotAccessPrivilege(anyString());
    when(seedlotSeedPlanZoneRepository.findAllBySeedlot_id(seedlotNumber)).thenReturn(List.of());
    when(seedlotCollectionGeometryRepository.findBySeedlotNumber(seedlotNumber))
        .thenReturn(Optional.empty());
    when(seedlotGeneticWorthService.getAllBySeedlotNumber(seedlotNumber)).thenReturn(List.of());
    when(oracleApiProvider.getSuperiorProvenance(42))
        .thenReturn(Optional.of(new SuperiorProvenanceDto(42, "FDC", "Fraser Valley")));

    SeedlotDto dto = seedlotService.getSingleSeedlotInfo(seedlotNumber);

    Assertions.assertNotNull(dto.getBclassDetail());
    SeedlotBclassDetailDto detail = dto.getBclassDetail();
    Assertions.assertEquals(42, detail.provenanceId());
    Assertions.assertEquals("Fraser Valley", detail.provenanceDescription());
    Assertions.assertTrue(detail.aouSpzList().isEmpty());
  }

  @Test
  @DisplayName("getSingleSeedlotInfo for B-class without a provenance skips the lookup")
  void getSingleSeedlotInfo_bclassNoProvenance_skipsLookup() {
    String seedlotNumber = "53001";
    Seedlot seedlot = new Seedlot(seedlotNumber);
    seedlot.setApplicantClientNumber(UserInfo.getDevClientNumber());
    seedlot.setGeneticClass(new GeneticClassEntity("B", "B class", DATE_RANGE));

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(seedlot));
    doNothing().when(loggedUserService).verifySeedlotAccessPrivilege(anyString());
    when(seedlotSeedPlanZoneRepository.findAllBySeedlot_id(seedlotNumber)).thenReturn(List.of());
    when(seedlotCollectionGeometryRepository.findBySeedlotNumber(seedlotNumber))
        .thenReturn(Optional.empty());
    when(seedlotGeneticWorthService.getAllBySeedlotNumber(seedlotNumber)).thenReturn(List.of());

    SeedlotBclassDetailDto detail =
        seedlotService.getSingleSeedlotInfo(seedlotNumber).getBclassDetail();

    Assertions.assertNull(detail.provenanceId());
    Assertions.assertNull(detail.provenanceDescription());
    verify(oracleApiProvider, never()).getSuperiorProvenance(any());
  }

  @Test
  @DisplayName("getSingleSeedlotInfo for B-class still loads when the provenance lookup fails")
  void getSingleSeedlotInfo_bclassProvenanceLookupFails_returnsIdOnly() {
    String seedlotNumber = "53001";
    Seedlot seedlot = new Seedlot(seedlotNumber);
    seedlot.setApplicantClientNumber(UserInfo.getDevClientNumber());
    seedlot.setGeneticClass(new GeneticClassEntity("B", "B class", DATE_RANGE));
    seedlot.setProvenanceId(42);

    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(seedlot));
    doNothing().when(loggedUserService).verifySeedlotAccessPrivilege(anyString());
    when(seedlotSeedPlanZoneRepository.findAllBySeedlot_id(seedlotNumber)).thenReturn(List.of());
    when(seedlotCollectionGeometryRepository.findBySeedlotNumber(seedlotNumber))
        .thenReturn(Optional.empty());
    when(seedlotGeneticWorthService.getAllBySeedlotNumber(seedlotNumber)).thenReturn(List.of());
    when(oracleApiProvider.getSuperiorProvenance(42)).thenThrow(new OracleApiProviderException());

    SeedlotBclassDetailDto detail =
        seedlotService.getSingleSeedlotInfo(seedlotNumber).getBclassDetail();

    Assertions.assertEquals(42, detail.provenanceId());
    Assertions.assertNull(detail.provenanceDescription());
  }

  @Test
  @DisplayName("submitSeedlotFormClassB pending seedlot succeeds and saves its collection polygon")
  void submitSeedlotFormClassB_pending_shouldSucceed() {
    String seedlotNumber = "53001";
    String geoJson =
        "{\"type\":\"MultiPolygon\",\"coordinates\":"
            + "[[[[-123.02,49.0],[-123.0,49.0],[-123.0,49.01],[-123.02,49.01],[-123.02,49.0]]]]}";
    Seedlot seedlot = new Seedlot(seedlotNumber);
    SeedlotStatusEntity pending =
        new SeedlotStatusEntity("PND", "Pending", DATE_RANGE);
    seedlot.setSeedlotStatus(pending);
    seedlot.setGeneticClass(new GeneticClassEntity("B", "B class", DATE_RANGE));

    SeedlotFormSubmissionDtoClassB form = bclassSubmission(geoJson, null);

    stubBclassSubmit(seedlot);

    SeedlotStatusResponseDto response =
        seedlotService.submitSeedlotFormClassB(seedlotNumber, form, false);

    Assertions.assertEquals(seedlotNumber, response.seedlotNumber());
    Assertions.assertEquals("SUB", response.seedlotStatusCode());
    verify(saveSeedlotFormService).deleteForm(seedlotNumber);
    verify(seedlotCollectionGeometryService)
        .saveOrUpdate(same(seedlot), eq(geoJson), eq("user@idir"));
    verify(seedlotOverrideService).applyOverrides(same(seedlot), eq(null), eq("user@idir"));
    // Area of use is derived server-side from the previous status, never from the request.
    verify(bclassAreaOfUseService).deriveAreaOfUse(same(seedlot), eq("PND"));
    verify(seedlotSeedPlanZoneRepository, never()).deleteAll(any());
    verify(seedlotSeedPlanZoneRepository, never()).saveAll(any());
    verify(seedlotGeneticWorthService, never()).saveSeedlotGenWorth(any(), any());
  }

  @Test
  @DisplayName("submitSeedlotFormClassB saves the area of use comment from a TSC admin")
  void submitSeedlotFormClassB_tscAdmin_savesAreaOfUseComment() {
    Seedlot seedlot = submittedBclassSeedlot("Old comment");
    stubBclassSubmit(seedlot);

    seedlotService.submitSeedlotFormClassB(
        seedlot.getId(), bclassSubmission(null, "  New comment  "), true);

    Assertions.assertEquals("New comment", seedlot.getAreaOfUseComment());
  }

  @Test
  @DisplayName("submitSeedlotFormClassB lets a TSC admin clear the area of use comment")
  void submitSeedlotFormClassB_tscAdminBlank_clearsAreaOfUseComment() {
    Seedlot seedlot = submittedBclassSeedlot("Old comment");
    stubBclassSubmit(seedlot);

    seedlotService.submitSeedlotFormClassB(seedlot.getId(), bclassSubmission(null, "   "), true);

    Assertions.assertNull(seedlot.getAreaOfUseComment());
  }

  @Test
  @DisplayName("submitSeedlotFormClassB keeps the stored area of use comment for other users")
  void submitSeedlotFormClassB_notTscAdmin_keepsAreaOfUseComment() {
    Seedlot seedlot = submittedBclassSeedlot("Old comment");
    stubBclassSubmit(seedlot);

    seedlotService.submitSeedlotFormClassB(
        seedlot.getId(), bclassSubmission(null, "Changed by applicant"), false);

    Assertions.assertEquals("Old comment", seedlot.getAreaOfUseComment());
  }

  private Seedlot submittedBclassSeedlot(String areaOfUseComment) {
    Seedlot seedlot = new Seedlot("53001");
    seedlot.setSeedlotStatus(new SeedlotStatusEntity("SUB", "Submitted", DATE_RANGE));
    seedlot.setGeneticClass(new GeneticClassEntity("B", "B class", DATE_RANGE));
    seedlot.setAreaOfUseComment(areaOfUseComment);
    return seedlot;
  }

  private SeedlotFormSubmissionDtoClassB bclassSubmission(
      String geoJson, String areaOfUseComment) {
    SeedlotFormCollectionDtoClassB collection =
        new SeedlotFormCollectionDtoClassB(
            "00012797",
            "00",
            LocalDate.of(2024, Month.SEPTEMBER, 1),
            LocalDate.of(2024, Month.SEPTEMBER, 30),
            new BigDecimal("2"),
            new BigDecimal("4"),
            new BigDecimal("8"),
            "comment",
            List.of(1),
            "South ridge",
            73,
            true,
            new BigDecimal("500"),
            "CLIMB",
            "M",
            true,
            "001",
            true,
            "GT5",
            false,
            null,
            49,
            30,
            0,
            123,
            0,
            0,
            800,
            600,
            1000,
            600,
            1000,
            49,
            0,
            50,
            0,
            122,
            0,
            124,
            0,
            0,
            0,
            0,
            0,
            areaOfUseComment,
            'N',
            'W',
            "CDF",
            "Coastal Douglas-fir",
            "mm",
            '1',
            12,
            geoJson);
    SeedlotFormOwnershipDto ownership =
        new SeedlotFormOwnershipDto(
            "00012797",
            "00",
            new BigDecimal("100"),
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            "CLA",
            "ITC");
    SeedlotFormInterimDto interim =
        new SeedlotFormInterimDto(
            "00012797",
            "00",
            LocalDate.of(2024, Month.OCTOBER, 1),
            LocalDate.of(2024, Month.OCTOBER, 31),
            null,
            "OCV");
    SeedlotFormExtractionDto extraction =
        new SeedlotFormExtractionDto(
            "00012797",
            "00",
            LocalDate.of(2024, Month.NOVEMBER, 1),
            LocalDate.of(2024, Month.NOVEMBER, 30),
            "00012797",
            "00",
            LocalDate.of(2024, Month.DECEMBER, 1),
            LocalDate.of(2024, Month.DECEMBER, 31));
    SeedlotFormSubmissionDtoClassB form =
        new SeedlotFormSubmissionDtoClassB(
            collection,
            List.of(ownership),
            interim,
            extraction,
            List.of(new SeedPlanZoneDto("M", "Maritime", false)),
            null);
    return form;
  }

  private void stubBclassSubmit(Seedlot seedlot) {
    String seedlotNumber = seedlot.getId();
    when(seedlotRepository.findById(seedlotNumber)).thenReturn(Optional.of(seedlot));
    doNothing().when(seedlotFormValidationService).validateBclassSeedlotForm(any(), any());
    doNothing().when(seedlotFormCollectionBclassMapper).applyToSeedlot(any(), any());
    doNothing()
        .when(seedlotCollectionMethodService)
        .saveConeCollectionMethods(any(), any(), anyBoolean());
    when(seedlotOwnerQuantityService.saveSeedlotFormStep2(any(), any(), anyBoolean()))
        .thenReturn(List.of());
    when(loggedUserService.getLoggedUserId()).thenReturn("user@idir");
    doNothing().when(seedlotCollectionGeometryService).saveOrUpdate(any(), any(), anyString());
    final SeedlotStatusEntity submitted =
        new SeedlotStatusEntity("SUB", "Submitted", DATE_RANGE);
    when(seedlotStatusService.getValidSeedlotStatus("SUB")).thenReturn(Optional.of(submitted));
    when(seedlotRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    doNothing().when(saveSeedlotFormService).deleteForm(seedlotNumber);
  }
}
