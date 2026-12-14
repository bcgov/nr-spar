package ca.bc.gov.oracleapi.endpoint.consep;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.bc.gov.oracleapi.dto.consep.CspRequestSearchResponseDto;
import ca.bc.gov.oracleapi.dto.consep.CspRequestView;
import ca.bc.gov.oracleapi.search.PageResponse;
import ca.bc.gov.oracleapi.search.PageResponse.PageMeta;
import ca.bc.gov.oracleapi.service.consep.CspRequestSearchService;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CspRequestSearchEndpoint.class)
@WithMockUser(username = "SPARTest", roles = "SPAR_TSC_SUPERVISOR")
class CspRequestSearchEndpointTest {

  private static final String SEARCH = "/api/csp-requests/search";

  private static final String BODY =
      """
      {
        "filter": { "criteria": [
          { "field": "sprRqstStatusSt", "operator": "IN", "values": ["PND", "COM"] }
        ]},
        "page": 0,
        "size": 20
      }
      """;

  @Autowired private MockMvc mockMvc;

  @MockitoBean private CspRequestSearchService cspRequestSearchService;

  @Test
  @DisplayName("Search defaults to the actual-dates view")
  void defaultsToActual() throws Exception {
    when(cspRequestSearchService.search(eq(CspRequestView.ACTUAL), any()))
        .thenReturn(new PageResponse<>(List.of(dummyRow()), new PageMeta(0, 20, 1, 1)));

    mockMvc
        .perform(
            post(SEARCH)
                .with(csrf().asHeader())
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].reqId").value("CSP20250001"))
        .andExpect(jsonPath("$.content[0].seedlotSample").value("60001"))
        .andExpect(jsonPath("$.page.totalElements").value(1));
  }

  @Test
  @DisplayName("The view query parameter picks the view")
  void ownersView() throws Exception {
    when(cspRequestSearchService.search(eq(CspRequestView.OWNERS), any()))
        .thenReturn(new PageResponse<>(List.of(), new PageMeta(0, 20, 0, 0)));

    mockMvc
        .perform(
            post(SEARCH)
                .param("view", "OWNERS")
                .with(csrf().asHeader())
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY))
        .andExpect(status().isOk());

    verify(cspRequestSearchService).search(eq(CspRequestView.OWNERS), any());
  }

  @Test
  @DisplayName("An unknown view is a 400")
  void unknownView() throws Exception {
    mockMvc
        .perform(
            post(SEARCH)
                .param("view", "SOMETIMES")
                .with(csrf().asHeader())
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY))
        .andExpect(status().isBadRequest());
  }

  private static CspRequestSearchResponseDto dummyRow() {
    return new CspRequestSearchResponseDto(10, "CSP20250001", "CSP20250001 ", " ", "CSP", "PND",
        "PND", null, "FDC", null, "60001", "60001", "A ", null, null, null, null, null, "00012345",
        "00", "TSC", null, null, "00012346", "00", "BCTS", null, null, "ITC", null, 0, 2025, 1,
        null, null, null, null, null, null, null, null, null, null, null);
  }
}
