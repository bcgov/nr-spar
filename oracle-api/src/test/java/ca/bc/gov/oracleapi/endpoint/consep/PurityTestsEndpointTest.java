package ca.bc.gov.oracleapi.endpoint.consep;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.bc.gov.oracleapi.dto.consep.ActivityFormDto;
import ca.bc.gov.oracleapi.dto.consep.PurityAutosaveFormDto;
import ca.bc.gov.oracleapi.dto.consep.PurityDebrisDto;
import ca.bc.gov.oracleapi.dto.consep.PurityDebrisFormDto;
import ca.bc.gov.oracleapi.dto.consep.PurityReplicateDto;
import ca.bc.gov.oracleapi.dto.consep.PurityReplicateFormDto;
import ca.bc.gov.oracleapi.dto.consep.PurityTestDto;
import ca.bc.gov.oracleapi.entity.consep.ActivityEntity;
import ca.bc.gov.oracleapi.response.ActivityMutationResult;
import ca.bc.gov.oracleapi.service.consep.ActivityService;
import ca.bc.gov.oracleapi.service.consep.PurityTestService;
import ca.bc.gov.oracleapi.service.consep.TestResultService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.MockitoAnnotations;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

@WebMvcTest(PurityTestsEndpoint.class)
@WithMockUser(username = "SPARTest", roles = "SPAR_TSC_SUPERVISOR")
class PurityTestsEndpointTest {

  private static final LocalDateTime UPDATE_TS = LocalDateTime.of(2024, 5, 1, 10, 15, 30);
  private static final String UPDATE_TS_PARAM = "2024-05-01T10:15:30";
  private static final LocalDateTime UPDATED_TS = UPDATE_TS.plusNanos(123456000);

  @Autowired
  private MockMvc mockMvc;

  @MockBean
  private PurityTestService purityTestService;

  @MockBean
  private ActivityService activityService;

  @MockBean
  private TestResultService testResultService;

  @InjectMocks
  private PurityTestsEndpoint purityTestsEndpoint;

  @Autowired
  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    mockMvc = MockMvcBuilders.standaloneSetup(purityTestsEndpoint)
        .setControllerAdvice(new ca.bc.gov.oracleapi.endpoint.RestExceptionEndpoint())
        .build();
  }

  private final ObjectMapper mapper = new ObjectMapper()
        .registerModule(new JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

  @Test
  @DisplayName("Get purity data for a ria key should succeed")
  void getPurityData_shouldSucceed() throws Exception {
    PurityReplicateDto replicate1 = new PurityReplicateDto(
        new BigDecimal(1234567890),
        1,
        new BigDecimal(12.345),
        new BigDecimal(45.678),
        new BigDecimal(58.901),
        0,
        "Equipment calibration issue."
    );
    PurityReplicateDto replicate2 = new PurityReplicateDto(
        new BigDecimal(1234567890),
        2,
        new BigDecimal(12.345),
        new BigDecimal(45.678),
        new BigDecimal(58.901),
        1,
        "Divergent weights."
    );

    PurityDebrisDto debris1 = new PurityDebrisDto(
        new BigDecimal(1234567890),
        1,
        null,
        1,
        "STD"
    );

    List<PurityReplicateDto> replicatesList = List.of(replicate1, replicate2);
    Optional<PurityTestDto> purityContent = Optional.of(
        new PurityTestDto(
            1,
            "Sample description",
            "MOI",
            new BigDecimal(12.345),
            1,
            "ABC123456",
            "60000",
            null,
            "A",
            "PLI",
            "PUR",
            "TST",
            "Comment for this test",
            LocalDateTime.parse("2013-08-01T00:00:00"),
            LocalDateTime.parse("2013-08-01T00:00:00"),
            LocalDateTime.parse("2013-08-01T00:00:00.123456"),
            replicatesList,
            List.of(debris1)
        ));

    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    BigDecimal riaKey = new BigDecimal(1234567890);
    when(purityTestService.getPurityTestData(riaKey)).thenReturn(purityContent);

    mockMvc
        .perform(
            get("/api/purity-tests/{riaKey}", riaKey)
                .with(csrf().asHeader())
                .header("Content-Type", "application/json")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.testCompleteInd").value(purityContent.get().testCompleteInd()))
        .andExpect(jsonPath("$.sampleDesc").value(purityContent.get().sampleDesc()))
        .andExpect(jsonPath("$.moistureStatus").value(purityContent.get().moistureStatus()))
        .andExpect(jsonPath("$.moisturePct").value(purityContent.get().moisturePct()))
        .andExpect(jsonPath("$.acceptResult").value(purityContent.get().acceptResult()))
        .andExpect(jsonPath("$.requestId").value(purityContent.get().requestId()))
        .andExpect(jsonPath("$.seedlotNumber").value(purityContent.get().seedlotNumber()))
        .andExpect(jsonPath("$.activityType").value(purityContent.get().activityType()))
        .andExpect(jsonPath("$.testCategoryCode").value(purityContent.get().testCategoryCode()))
        .andExpect(jsonPath("$.riaComment").value(purityContent.get().riaComment()))
        .andExpect(jsonPath("$.updateTimestamp").value("2013-08-01T00:00:00.123456"))
        .andExpect(jsonPath("$.actualBeginDateTime")
            .value(purityContent.get().actualBeginDateTime().format(formatter)))
        .andExpect(jsonPath("$.actualEndDateTime")
            .value(purityContent.get().actualEndDateTime().format(formatter)))
        .andExpect(jsonPath("$.replicatesList[0].riaKey")
            .value(purityContent.get().replicatesList().get(0).riaKey()))
        .andExpect(jsonPath("$.replicatesList[0].replicateNumber")
            .value(purityContent.get().replicatesList().get(0).replicateNumber()))
        .andExpect(jsonPath("$.replicatesList[0].pureSeedWeight")
            .value(purityContent.get().replicatesList().get(0).pureSeedWeight()))
        .andExpect(jsonPath("$.replicatesList[0].otherSeedWeight")
            .value(purityContent.get().replicatesList().get(0).otherSeedWeight()))
        .andExpect(jsonPath("$.replicatesList[0].inertMttrWeight")
            .value(purityContent.get().replicatesList().get(0).inertMttrWeight()))
        .andExpect(jsonPath("$.replicatesList[0].replicateAccInd")
            .value(purityContent.get().replicatesList().get(0).replicateAccInd()))
        .andExpect(jsonPath("$.replicatesList[0].overrideReason")
            .value(purityContent.get().replicatesList().get(0).overrideReason()))
        .andExpect(jsonPath("$.replicatesList[1].riaKey")
            .value(purityContent.get().replicatesList().get(1).riaKey()))
        .andExpect(jsonPath("$.replicatesList[1].replicateNumber")
            .value(purityContent.get().replicatesList().get(1).replicateNumber()))
        .andExpect(jsonPath("$.replicatesList[1].pureSeedWeight")
            .value(purityContent.get().replicatesList().get(1).pureSeedWeight()))
        .andExpect(jsonPath("$.replicatesList[1].otherSeedWeight")
            .value(purityContent.get().replicatesList().get(1).otherSeedWeight()))
        .andExpect(jsonPath("$.replicatesList[1].inertMttrWeight")
            .value(purityContent.get().replicatesList().get(1).inertMttrWeight()))
        .andExpect(jsonPath("$.replicatesList[1].replicateAccInd")
            .value(purityContent.get().replicatesList().get(1).replicateAccInd()))
        .andExpect(jsonPath("$.replicatesList[1].overrideReason")
            .value(purityContent.get().replicatesList().get(1).overrideReason()))
        .andExpect(jsonPath("$.debrisList[0].riaKey")
            .value(purityContent.get().debrisList().get(0).riaKey()))
        .andExpect(jsonPath("$.debrisList[0].replicateNumber")
            .value(purityContent.get().debrisList().get(0).replicateNumber()))
        .andExpect(jsonPath("$.debrisList[0].debrisRank")
            .value(purityContent.get().debrisList().get(0).debrisRank()))
        .andExpect(jsonPath("$.debrisList[0].debrisTypeCode")
            .value(purityContent.get().debrisList().get(0).debrisTypeCode()))
        .andReturn();
  }

  @Test
  @DisplayName("Purity 'get' endpoint should return empty for invalid values.")
  void getPurityDataInvalidKeyShouldReturnEmpty() throws Exception {
    BigDecimal riaKey = new BigDecimal(1234567890);

    when(purityTestService.getPurityTestData(riaKey))
        .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

    mockMvc
        .perform(
             get("/api/purity-tests/{riaKey}", riaKey)
                 .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Purity 'get' endpoint should return not found for empty parameter")
  void getPurityDataEmptyParameter() throws Exception {
    mockMvc
        .perform(get("/api/purity-tests/").contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound());
  }

  private static final BigDecimal RIA_KEY = new BigDecimal(1234567890);
  private static final LocalDateTime TS = LocalDateTime.parse("2013-08-01T00:00:00");

  private static ActivityFormDto activity(String comment, LocalDateTime updateTimestamp) {
    return new ActivityFormDto("STD", TS, TS, comment, updateTimestamp);
  }

  private ResultActions putAutosave(PurityAutosaveFormDto dto) throws Exception {
    return mockMvc.perform(put("/api/purity-tests/{riaKey}", RIA_KEY)
        .with(csrf().asHeader())
        .contentType(MediaType.APPLICATION_JSON)
        .accept(MediaType.APPLICATION_JSON)
        .content(mapper.writeValueAsString(dto)));
  }

  @Test
  @DisplayName("PUT autosave saves the activity and replicates and returns the activity")
  void autosave_shouldSucceed() throws Exception {
    PurityAutosaveFormDto dto = new PurityAutosaveFormDto(activity("New comment", TS), List.of(
        new PurityReplicateFormDto(1, new BigDecimal("1.1"), new BigDecimal("2.2"),
        new BigDecimal("3.3"), 1, null)));
    ActivityEntity saved = new ActivityEntity();
    saved.setRiaKey(RIA_KEY);
    saved.setRiaComment("New comment");
    saved.setUpdateTimestamp(LocalDateTime.parse("2013-08-02T00:00:00"));
    when(purityTestService.autosave(RIA_KEY, dto)).thenReturn(saved);

    putAutosave(dto)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.riaComment").value("New comment"))
        .andExpect(jsonPath("$.updateTimestamp").value("2013-08-02T00:00:00"));
  }

  @Test
  @DisplayName("PUT autosave accepts a partial activity record (dates and category unset)")
  void autosave_partialRecord_isAccepted() throws Exception {
    PurityAutosaveFormDto dto = new PurityAutosaveFormDto(
        new ActivityFormDto(null, null, null, null, TS), List.of());
    when(purityTestService.autosave(RIA_KEY, dto)).thenReturn(new ActivityEntity());

    putAutosave(dto).andExpect(status().isOk());
  }

  @Test
  @DisplayName("PUT autosave returns 409 on optimistic lock conflict")
  void autosave_conflict_returns409() throws Exception {
    doThrow(new ResponseStatusException(HttpStatus.CONFLICT,
            "Activity was modified by another user; reload and retry"))
        .when(purityTestService).autosave(any(), any());

    putAutosave(new PurityAutosaveFormDto(activity("c", TS), List.of()))
        .andExpect(status().isConflict());
  }

  @Test
  @DisplayName("PUT autosave returns 400 without the updateTimestamp it locks on")
  void autosave_missingTimestamp_returns400() throws Exception {
    mockMvc.perform(put("/api/purity-tests/{riaKey}", RIA_KEY)
            .with(csrf().asHeader()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"activity\":{\"riaComment\":\"c\"},\"replicates\":[]}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void autosave_acceptsNullAndPreservesFractionalTimestamp() throws Exception {
    PurityAutosaveFormDto legacy = new PurityAutosaveFormDto(activity("legacy", null), List.of());
    ActivityEntity saved = new ActivityEntity();
    saved.setUpdateTimestamp(LocalDateTime.parse("2013-08-02T00:00:00.123456"));
    when(purityTestService.autosave(RIA_KEY, legacy)).thenReturn(saved);
    putAutosave(legacy).andExpect(status().isOk())
        .andExpect(jsonPath("$.updateTimestamp").value("2013-08-02T00:00:00.123456"));

    PurityAutosaveFormDto next = new PurityAutosaveFormDto(
        activity("next", saved.getUpdateTimestamp()), List.of());
    when(purityTestService.autosave(RIA_KEY, next)).thenReturn(saved);
    putAutosave(next).andExpect(status().isOk());
  }

  @Test
  @DisplayName("PUT autosave returns 400 when the comment exceeds the column")
  void autosave_commentTooLong_returns400() throws Exception {
    putAutosave(new PurityAutosaveFormDto(activity("x".repeat(2001), TS), List.of()))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("PUT autosave returns 400 when a replicate has no replicateNumber")
  void autosave_missingReplicateNumber_returns400() throws Exception {
    putAutosave(new PurityAutosaveFormDto(activity("c", TS), List.of(
        new PurityReplicateFormDto(null, null, null, null, 0, null))))
        .andExpect(status().isBadRequest());
  }


  void validatePurityTestData_Success() throws Exception {
    BigDecimal riaKey = BigDecimal.valueOf(123);
    PurityTestDto dto = mock(PurityTestDto.class);

    when(purityTestService.getPurityTestData(riaKey)).thenReturn(Optional.of(dto));
    when(dto.replicatesList()).thenReturn(null);
    when(dto.actualBeginDateTime()).thenReturn(null);
    when(dto.actualEndDateTime()).thenReturn(null);
    when(dto.testCategoryCode()).thenReturn(null);

    doNothing().when(purityTestService).validatePurityReplicateData(any());
    doNothing().when(activityService).validateActivityData(any());
    doNothing().when(testResultService).updateTestResultStatusToCompleted(riaKey);

    mockMvc
        .perform(post("/api/purity-tests/validate/{riaKey}", riaKey)
            .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk());
  }


  @Test
  void validatePurityData_BadRequest() throws Exception {
    BigDecimal riaKey = BigDecimal.valueOf(123);

    when(purityTestService.getPurityTestData(riaKey))
        .thenThrow(new ResponseStatusException(
           org.springframework.http.HttpStatus.BAD_REQUEST,
           "Invalid request"));

    mockMvc.perform(get("/api/purity-tests/validate/{riaKey}", riaKey)
                .contentType(MediaType.APPLICATION_JSON))
           .andExpect(status().isBadRequest());
  }

  @Test
  void acceptPurityData_Success() throws Exception {
    BigDecimal riaKey = BigDecimal.valueOf(123);

    doNothing().when(testResultService).acceptTestResult(riaKey);

    mockMvc.perform(get("/api/purity-tests/accept/{riaKey}", riaKey)
                .contentType(MediaType.APPLICATION_JSON))
           .andExpect(status().isOk());
  }

  @Test
  void acceptPurityData_BadRequest() throws Exception {
    BigDecimal riaKey = BigDecimal.valueOf(123);

    doThrow(new ResponseStatusException(
        org.springframework.http.HttpStatus.BAD_REQUEST,
        "Invalid request"))
      .when(testResultService).acceptTestResult(riaKey);

    mockMvc.perform(get("/api/purity-tests/accept/{riaKey}", riaKey)
                .contentType(MediaType.APPLICATION_JSON))
           .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("Delete a replicate entry should succeed")
  void deleteReplicate_shouldSucceed() throws Exception {
    BigDecimal riaKey = new BigDecimal(1234567890);
    Integer replicateNumber = 1;

    when(purityTestService.deleteSinglePurityReplicate(riaKey, replicateNumber, UPDATE_TS))
        .thenReturn(new ActivityMutationResult<>(replicateNumber, UPDATED_TS));

    mockMvc.perform(delete("/api/purity-tests/{riaKey}/{replicateNumber}", riaKey,
            replicateNumber).param("updateTimestamp", UPDATE_TS_PARAM)
            .with(csrf().asHeader()).contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(header().string(
            ActivityMutationResult.UPDATE_TIMESTAMP_HEADER, UPDATED_TS.toString()));
  }

  @Test
  void deleteReplicate_acceptsExplicitEmptyLegacyTimestamp() throws Exception {
    when(purityTestService.deleteSinglePurityReplicate(
        new BigDecimal("123"), 1, null))
        .thenReturn(new ActivityMutationResult<>(1, UPDATED_TS));

    mockMvc.perform(delete("/api/purity-tests/{riaKey}/{replicateNumber}", 123, 1)
            .param("updateTimestamp", "")
            .with(csrf().asHeader()))
        .andExpect(status().isOk())
        .andExpect(header().string(
            ActivityMutationResult.UPDATE_TIMESTAMP_HEADER, UPDATED_TS.toString()));
    org.mockito.Mockito.verify(purityTestService)
        .deleteSinglePurityReplicate(new BigDecimal("123"), 1, null);
  }

  @Test
  void deleteReplicates_returnsUpdatedVersionHeader() throws Exception {
    BigDecimal riaKey = new BigDecimal("1234567890");
    List<Integer> replicateNumbers = List.of(1, 2);
    when(purityTestService.deletePurityReplicates(riaKey, replicateNumbers, UPDATE_TS))
        .thenReturn(new ActivityMutationResult<>(replicateNumbers, UPDATED_TS));

    mockMvc.perform(delete("/api/purity-tests/{riaKey}/replicates", riaKey)
            .param("ids", "1,2")
            .param("updateTimestamp", UPDATE_TS_PARAM)
            .with(csrf().asHeader()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0]").value(1))
        .andExpect(jsonPath("$[1]").value(2))
        .andExpect(header().string(
            ActivityMutationResult.UPDATE_TIMESTAMP_HEADER, UPDATED_TS.toString()));
  }

  @Test
  void deleteReplicate_rejectsMalformedTimestamp() throws Exception {
    mockMvc.perform(delete("/api/purity-tests/{riaKey}/{replicateNumber}", 123, 1)
            .param("updateTimestamp", "not-a-date")
            .with(csrf().asHeader()))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("Delete a replicate entry should return 404 when not found")
  void deleteReplicate_shouldReturnNotFound() throws Exception {
    BigDecimal riaKey = new BigDecimal(1234567890);
    Integer replicateNumber = 1;

    doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND)).when(purityTestService)
        .deleteSinglePurityReplicate(riaKey, replicateNumber, UPDATE_TS);

    mockMvc.perform(delete("/api/purity-tests/{riaKey}/{replicateNumber}", riaKey,
            replicateNumber).param("updateTimestamp", UPDATE_TS_PARAM)
            .with(csrf().asHeader()).contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Update multiple debris entities")
  void updateDebrisField_shouldReturnUpdatedDebrisList() throws Exception {
    BigDecimal riaKey = new BigDecimal("1234567890");

    PurityDebrisDto dto1 = new PurityDebrisDto(riaKey, 1, null, 1, "ABC");
    PurityDebrisDto dto2 = new PurityDebrisDto(riaKey, 1, null, 2, "DEF");

    PurityDebrisFormDto debrisForm1 = new PurityDebrisFormDto(1, 1, "ABC");
    PurityDebrisFormDto debrisForm2 = new PurityDebrisFormDto(1, 2, "DEF");

    List<PurityDebrisFormDto> debrisFormList = List.of(debrisForm1, debrisForm2);
    List<PurityDebrisDto> debrisDtos = List.of(dto1, dto2);

    when(purityTestService.updateDebris(eq(riaKey), eq(debrisFormList), eq(UPDATE_TS)))
        .thenReturn(new ActivityMutationResult<>(debrisDtos, UPDATED_TS));

    mockMvc.perform(patch("/api/purity-tests/debris/{riaKey}", riaKey)
          .param("updateTimestamp", UPDATE_TS_PARAM)
          .with(csrf().asHeader())
          .contentType(MediaType.APPLICATION_JSON)
          .accept(MediaType.APPLICATION_JSON)
          .content(objectMapper.writeValueAsString(debrisFormList)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].replicateNumber").value(1))
        .andExpect(jsonPath("$[0].debrisRank").value(1))
        .andExpect(jsonPath("$[0].debrisTypeCode").value("ABC"))
        .andExpect(jsonPath("$[1].replicateNumber").value(1))
        .andExpect(jsonPath("$[1].debrisRank").value(2))
        .andExpect(jsonPath("$[1].debrisTypeCode").value("DEF"))
        .andExpect(header().string(
            ActivityMutationResult.UPDATE_TIMESTAMP_HEADER, UPDATED_TS.toString()));
  }

  @Test
  @DisplayName("Update a single debris entry")
  void updateSingleDebris_shouldSucceed() throws Exception {
    BigDecimal riaKey = new BigDecimal("1234567890");

    PurityDebrisFormDto debrisForm = new PurityDebrisFormDto(1, 1, "ABC");

    PurityDebrisDto updatedDto = new PurityDebrisDto(riaKey, 1, null, 1, "ABC");

    when(purityTestService.updateDebris(eq(riaKey), eq(List.of(debrisForm)), eq(UPDATE_TS)))
        .thenReturn(new ActivityMutationResult<>(List.of(updatedDto), UPDATED_TS));

    mockMvc.perform(patch("/api/purity-tests/debris/{riaKey}", riaKey)
            .param("updateTimestamp", UPDATE_TS_PARAM)
            .with(csrf().asHeader())
            .contentType(MediaType.APPLICATION_JSON)
            .accept(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(List.of(debrisForm))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].replicateNumber").value(1))
        .andExpect(jsonPath("$[0].debrisRank").value(1))
        .andExpect(jsonPath("$[0].debrisTypeCode").value("ABC"))
        .andExpect(header().string(
            ActivityMutationResult.UPDATE_TIMESTAMP_HEADER, UPDATED_TS.toString()));
  }

  @Test
  @DisplayName("Update debris entities should return 400 when service throws BAD_REQUEST")
  void updateDebris_shouldReturnBadRequest() throws Exception {
    BigDecimal riaKey = BigDecimal.valueOf(1234567890);

    when(purityTestService.updateDebris(eq(riaKey), eq(List.of()), eq(UPDATE_TS)))
        .thenThrow(new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Invalid debris data"));

    mockMvc.perform(patch("/api/purity-tests/debris/{riaKey}", riaKey)
            .param("updateTimestamp", UPDATE_TS_PARAM)
            .with(csrf().asHeader())
            .contentType(MediaType.APPLICATION_JSON)
            .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("Delete a debris should succeed")
  void deleteDebris_shouldSucceed() throws Exception {
    BigDecimal riaKey = new BigDecimal("1234567890");
    int replicateNumber = 1;
    int debrisRank = 2;

    PurityDebrisDto remainingDebris = new PurityDebrisDto(
        riaKey, replicateNumber, null, 1, "ABC"
    );

    List<PurityDebrisDto> updatedList = List.of(remainingDebris);

    when(purityTestService.deletePurityDebris(riaKey, replicateNumber, debrisRank, UPDATE_TS))
        .thenReturn(new ActivityMutationResult<>(updatedList, UPDATED_TS));

    mockMvc.perform(delete("/api/purity-tests/debris/{riaKey}/{replicateNumber}/{debrisRank}",
            riaKey, replicateNumber, debrisRank)
            .param("updateTimestamp", UPDATE_TS_PARAM)
            .with(csrf().asHeader())
            .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].debrisRank").value(1))
        .andExpect(jsonPath("$[0].debrisTypeCode").value("ABC"))
        .andExpect(header().string(
            ActivityMutationResult.UPDATE_TIMESTAMP_HEADER, UPDATED_TS.toString()));
  }

  @Test
  @DisplayName("Delete debris should return 404 when not found")
  void deleteDebris_shouldReturnNotFound() throws Exception {
    BigDecimal riaKey = new BigDecimal("1234567890");
    int replicateNumber = 1;
    int debrisRank = 2;

    doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND))
        .when(purityTestService).deletePurityDebris(riaKey, replicateNumber, debrisRank, UPDATE_TS);

    mockMvc.perform(delete("/api/purity-tests/debris/{riaKey}/{replicateNumber}/{debrisRank}",
            riaKey, replicateNumber, debrisRank)
            .param("updateTimestamp", UPDATE_TS_PARAM)
            .with(csrf().asHeader())
            .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Stale updateTimestamp returns 409 with the EDIT_CONFLICT body")
  void deleteDebris_staleTimestamp_returnsEditConflictBody() throws Exception {
    BigDecimal riaKey = new BigDecimal("1234567890");
    LocalDateTime current = UPDATE_TS.plusMinutes(5).plusNanos(123456000);
    doThrow(new ca.bc.gov.oracleapi.exception.EditConflictException(
        ca.bc.gov.oracleapi.exception.EditConflictException.DEFAULT_MESSAGE, current))
        .when(purityTestService).deletePurityDebris(riaKey, 1, 1, UPDATE_TS);

    mockMvc.perform(delete("/api/purity-tests/debris/{riaKey}/{replicateNumber}/{debrisRank}",
            riaKey, 1, 1)
            .param("updateTimestamp", UPDATE_TS_PARAM)
            .with(csrf().asHeader())
            .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("EDIT_CONFLICT"))
        .andExpect(jsonPath("$.errorMessage").isNotEmpty())
        .andExpect(jsonPath("$.currentUpdateTimestamp").value("2024-05-01T10:20:30.123456"));
  }

  @Test
  @DisplayName("Missing updateTimestamp returns 400")
  void deleteReplicate_missingTimestamp_returnsBadRequest() throws Exception {
    mockMvc.perform(delete("/api/purity-tests/{riaKey}/{replicateNumber}", 1234567890, 1)
            .with(csrf().asHeader()).contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isBadRequest());
  }
}
