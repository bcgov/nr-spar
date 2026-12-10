package ca.bc.gov.oracleapi.endpoint;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.bc.gov.oracleapi.dto.CodeDescriptionDto;
import ca.bc.gov.oracleapi.entity.SeedCoastAreaCodeEntity;
import ca.bc.gov.oracleapi.mapper.CodeDescriptionMapperImpl;
import ca.bc.gov.oracleapi.repository.SeedCoastAreaRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SeedCoastAreaEndpoint.class)
@Import(CodeDescriptionMapperImpl.class)
@WithMockUser(username = "SPARTest", roles = "SPAR_NONMINISTRY_ORCHARD")
class SeedCoastAreaCodeEntityEndpointTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private SeedCoastAreaRepository seedCoastAreaRepository;

  @Test
  @DisplayName("findAllSuccessTest")
  void findAllSuccessTest() throws Exception {
    when(seedCoastAreaRepository.findAllValid())
        .thenReturn(
            List.of(
                dto("N", "North Coast", "1905-01-01", "9999-12-31"),
                dto("S", "South Coast", "1905-01-01", "9999-12-31")));

    mockMvc
        .perform(
            get("/api/seed-coast-areas")
                .with(csrf().asHeader())
                .header("Content-Type", "application/json")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].code").value("N"))
        .andExpect(jsonPath("$[0].description").value("North Coast"))
        .andExpect(jsonPath("$[0].effectiveDate").value("1905-01-01"))
        .andExpect(jsonPath("$[0].expiryDate").value("9999-12-31"))
        .andExpect(jsonPath("$[1].code").value("S"))
        .andExpect(jsonPath("$[1].description").value("South Coast"))
        .andReturn();

    verify(seedCoastAreaRepository, never()).findAll();
  }

  @Test
  @DisplayName("includeExpired=true returns expired areas too")
  void findAllIncludeExpiredTest() throws Exception {
    when(seedCoastAreaRepository.findAll())
        .thenReturn(
            List.of(
                entity("N", "North Coast", "1905-01-01", "9999-12-31"),
                entity("X", "Expired area", "2002-01-01", "2022-09-30")));

    mockMvc
        .perform(
            get("/api/seed-coast-areas")
                .param("includeExpired", "true")
                .with(csrf().asHeader())
                .header("Content-Type", "application/json")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[1].code").value("X"))
        .andExpect(jsonPath("$[1].description").value("Expired area"))
        .andExpect(jsonPath("$[1].effectiveDate").value("2002-01-01"))
        .andExpect(jsonPath("$[1].expiryDate").value("2022-09-30"))
        .andReturn();

    verify(seedCoastAreaRepository, never()).findAllValid();
  }

  private static CodeDescriptionDto dto(
      String code, String description, String effectiveDate, String expiryDate) {
    return new CodeDescriptionDto(
        code, description, LocalDate.parse(effectiveDate), LocalDate.parse(expiryDate));
  }

  private static SeedCoastAreaCodeEntity entity(
      String code, String description, String effectiveDate, String expiryDate) {
    SeedCoastAreaCodeEntity entity = new SeedCoastAreaCodeEntity();
    entity.setCode(code);
    entity.setDescription(description);
    entity.setEffectiveDate(LocalDate.parse(effectiveDate));
    entity.setExpiryDate(LocalDate.parse(expiryDate));
    return entity;
  }

  @Test
  @DisplayName("findAllNoAuthorizedTest")
  @WithAnonymousUser
  void findAllNoAuthorizedTest() throws Exception {
    mockMvc
        .perform(
            get("/api/seed-coast-areas")
                .with(csrf().asHeader())
                .header("Content-Type", "application/json")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isUnauthorized())
        .andReturn();
  }
}
