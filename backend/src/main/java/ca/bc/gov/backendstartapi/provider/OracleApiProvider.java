package ca.bc.gov.backendstartapi.provider;

import ca.bc.gov.backendstartapi.config.ProvidersConfig;
import ca.bc.gov.backendstartapi.config.SparLog;
import ca.bc.gov.backendstartapi.dto.CodeDescriptionDto;
import ca.bc.gov.backendstartapi.dto.GeospatialOracleResDto;
import ca.bc.gov.backendstartapi.dto.OrchardDto;
import ca.bc.gov.backendstartapi.dto.OrchardSpuDto;
import ca.bc.gov.backendstartapi.dto.ParentTreeDto;
import ca.bc.gov.backendstartapi.dto.SeedlotSpeciesDto;
import ca.bc.gov.backendstartapi.dto.oracle.AreaOfUseDto;
import ca.bc.gov.backendstartapi.dto.oracle.OrgUnitDistrictDto;
import ca.bc.gov.backendstartapi.dto.oracle.SpuDto;
import ca.bc.gov.backendstartapi.dto.oracle.SpzCoastInteriorDto;
import ca.bc.gov.backendstartapi.dto.oracle.SpzDto;
import ca.bc.gov.backendstartapi.dto.oracle.SuperiorProvenanceDto;
import ca.bc.gov.backendstartapi.dto.oracle.TransferLimitDto;
import ca.bc.gov.backendstartapi.exception.OracleApiProviderException;
import ca.bc.gov.backendstartapi.filter.RequestCorrelation;
import ca.bc.gov.backendstartapi.security.LoggedUserService;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

/** This class contains methods for fetching data from Oracle REST API. */
@Component
@Qualifier("oracleApi")
public class OracleApiProvider implements Provider {

  private final LoggedUserService loggedUserService;

  private final ProvidersConfig providersConfig;

  private final RestTemplate restTemplate;

  private final String rootUri;

  private static final String PROVIDER = "Oracle API";

  OracleApiProvider(
      LoggedUserService loggedUserService,
      ProvidersConfig providersConfig,
      RestTemplateBuilder templateBuilder) {
    this.loggedUserService = loggedUserService;
    this.providersConfig = providersConfig;
    this.restTemplate = templateBuilder.build();
    this.rootUri = this.providersConfig.getOracleApiBaseUri();
  }

  /**
   * Find all Parent Tree and Genetic Quality to an Orchard.
   *
   * @param orchardId Orchard's identification.
   * @param spuId SPU's identification.
   * @return An {@link Optional} of {@link OrchardSpuDto}
   */
  @Override
  public Optional<OrchardSpuDto> findOrchardParentTreeGeneticQualityData(
      String orchardId, int spuId) {
    String apiUrl =
        String.format("%s/api/orchards/parent-tree-genetic-quality/{orchardId}/{spuId}", rootUri);

    SparLog.info("Starting {} request to {}", PROVIDER, apiUrl);

    try {
      ResponseEntity<OrchardSpuDto> response =
          restTemplate.exchange(
              apiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              OrchardSpuDto.class,
              createParamsMap("orchardId", orchardId, "spuId", String.valueOf(spuId)));

      SparLog.info("Finished {} request - 200 OK!", PROVIDER);
      return Optional.of(response.getBody());
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "Finished {} request - Response code error: {}", PROVIDER, httpExc.getStatusCode());
    }

    return Optional.empty();
  }

  /**
   * Finds all orchards with the provided vegCode from oracle-api.
   *
   * @param vegCode The vegetation code of a seedlot.
   * @return An {@link List} of {@link ParentTreeDto}
   */
  @Override
  public List<OrchardDto> findOrchardsByVegCode(String vegCode) {
    String oracleApiUrl = String.format("%s/api/orchards/vegetation-codes/{vegCode}", rootUri);

    SparLog.info("Starting {} - {} request to {}", PROVIDER, "findOrchardsByVegCode", oracleApiUrl);

    try {
      ResponseEntity<List<OrchardDto>> orchardsResult =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              new ParameterizedTypeReference<List<OrchardDto>>() {},
              createParamsMap("vegCode", vegCode));
      List<OrchardDto> list = orchardsResult.getBody();
      int size = list == null ? 0 : list.size();
      SparLog.info("GET orchards by vegCode from Oracle - Success response with size: {}!", size);
      return list;
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET orchards by vegCode from Oracle - Response code error: {}, {}",
          httpExc.getStatusCode(),
          httpExc.getMessage());
      throw new ResponseStatusException(httpExc.getStatusCode(), httpExc.getMessage());
    }
  }

  @Override
  public List<GeospatialOracleResDto> getPtGeospatialDataByIdList(List<Long> ptIds) {
    String oracleApiUrl = String.format("%s/api/parent-trees/geospatial-data", rootUri);

    SparLog.info(
        "Starting {} - {} request to {}", PROVIDER, "getParentTreeLatLongByIdList", oracleApiUrl);

    try {
      StringBuilder sb = new StringBuilder("[");
      ptIds.forEach(
          (id) -> {
            if (ptIds.indexOf(id) > 0) {
              sb.append(",");
            }
            sb.append("{").append("\"parentTreeId\":").append(id).append("}");
          });
      sb.append("]");
      HttpEntity<String> requestEntity = new HttpEntity<>(sb.toString(), addHttpHeaders());

      ResponseEntity<List<GeospatialOracleResDto>> ptreeResponse =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.POST,
              requestEntity,
              new ParameterizedTypeReference<List<GeospatialOracleResDto>>() {});

      List<GeospatialOracleResDto> list = ptreeResponse.getBody();
      int size = list == null ? 0 : list.size();
      SparLog.info(
          "GET parent tree lat long from Oracle - Success response with {} record(s)!", size);
      return list;
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET parent tree lat long from Oracle - Response code error: {}, {}",
          httpExc.getStatusCode(),
          httpExc.getMessage());
      throw new ResponseStatusException(httpExc.getStatusCode(), httpExc.getMessage());
    }
  }

  /**
   * Fetch the seedlot and species (vegetation code) mapped to a request key from oracle-api.
   *
   * @param requestKey the request key to look up
   * @return the {@link SeedlotSpeciesDto} mapped to the request key
   * @throws ResponseStatusException propagating the oracle-api status (e.g. 404) on error
   */
  @Override
  public SeedlotSpeciesDto getSeedlotAndSpeciesByRequestKey(Long requestKey) {
    String oracleApiUrl =
        String.format(
            "%s/api/request-seedlot-and-veglot/seedlot-species/{requestKey}", rootUri);

    SparLog.info(
        "Starting {} - {} request to {}", PROVIDER, "getSeedlotAndSpeciesByRequestKey",
        oracleApiUrl);

    try {
      ResponseEntity<SeedlotSpeciesDto> response =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              SeedlotSpeciesDto.class,
              createParamsMap("requestKey", requestKey.toString()));
      SparLog.info("GET seedlot and species by request key - Success response!");
      return response.getBody();
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET seedlot and species by request key - Response code error: {}",
          httpExc.getStatusCode());
      throw new ResponseStatusException(httpExc.getStatusCode(), httpExc.getMessage());
    }
  }

  @Override
  public String[] addAuthorizationHeader() {
    String token = this.loggedUserService.getLoggedUserToken();
    return new String[] {"Authorization", "Bearer " + token};
  }

  @Override
  public HttpHeaders addHttpHeaders() {
    HttpHeaders headers = new HttpHeaders();
    headers.set("Content-Type", MediaType.APPLICATION_JSON_VALUE);

    String[] authorization = addAuthorizationHeader();
    headers.set(authorization[0], authorization[1]);

    // For distributed log tracing
    String correlationId = RequestCorrelation.getId();
    headers.set(RequestCorrelation.CORRELATION_ID_HEADER, correlationId);

    return headers;
  }

  /**
   * Finds all orchards with the provided vegCode from oracle-api.
   *
   * @param spuId The seed plan unit id.
   * @return An {@link List} of {@link OrchardDto}
   */
  @Override
  public Optional<AreaOfUseDto> getAreaOfUseData(Integer spuId) {
    String oracleApiUrl = String.format("%s/api/area-of-use/spu/{spuId}", rootUri);

    SparLog.info("Starting {} - {} request to {}", PROVIDER, "getAreaOfUseData", oracleApiUrl);

    try {
      ResponseEntity<AreaOfUseDto> areaOfUseRes =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              new ParameterizedTypeReference<AreaOfUseDto>() {},
              createParamsMap("spuId", spuId.toString()));
      SparLog.info("GET orchards by vegCode from oracle - Success response!");
      return Optional.of(areaOfUseRes.getBody());
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET orchards by vegCode from oracle - Response code error: {}", httpExc.getStatusCode());
    }

    return Optional.empty();
  }

  /**
   * Find the seed plan zones of a genetic class that apply to a species.
   *
   * @param vegCode the seedlot species
   * @param geneticClass the genetic class code, 'A' or 'B'
   * @return A {@link List} of {@link SpzDto}
   */
  @Override
  public List<SpzDto> getSpzListByVegCode(String vegCode, String geneticClass) {
    String oracleApiUrl =
        String.format(
            "%s/api/area-of-use/spz-list/vegetation-code/{vegCode}?geneticClass={geneticClass}",
            rootUri);

    SparLog.info("Starting {} - {} request to {}", PROVIDER, "getSpzListByVegCode", oracleApiUrl);

    try {
      ResponseEntity<List<SpzDto>> spzResult =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              new ParameterizedTypeReference<List<SpzDto>>() {},
              createParamsMap("vegCode", vegCode, "geneticClass", geneticClass));
      List<SpzDto> list = spzResult.getBody();
      int size = list == null ? 0 : list.size();
      SparLog.info("GET spz list by vegCode from Oracle - Success response with size: {}!", size);
      return list == null ? List.of() : list;
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET spz list by vegCode from Oracle - Response code error: {}, {}",
          httpExc.getStatusCode(),
          httpExc.getMessage());
      throw new ResponseStatusException(httpExc.getStatusCode(), httpExc.getMessage());
    }
  }

  @Override
  public Optional<OrchardDto> findOrchardById(String orchardId) {
    String oracleApiUrl = String.format("%s/api/orchards/{orchardId}", rootUri);

    SparLog.info("Starting {} - {} request to {}", PROVIDER, "findOrchardById", oracleApiUrl);

    try {
      ResponseEntity<OrchardDto> areaOfUseRes =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              new ParameterizedTypeReference<OrchardDto>() {},
              createParamsMap("orchardId", orchardId));
      SparLog.info("GET orchard by id - Success response!");
      return Optional.of(areaOfUseRes.getBody());
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET orchards by vegCode from oracle - Response code error: {}", httpExc.getStatusCode());
    }

    return Optional.empty();
  }

  @Override
  public Optional<SpuDto> getSpuById(Integer spuId) {
    String oracleApiUrl = String.format("%s/api/seed-plan-unit/{spuId}", rootUri);

    SparLog.info("Starting {} - {} request to {}", PROVIDER, "getSpuById", oracleApiUrl);

    try {
      ResponseEntity<SpuDto> spuDtoRes =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              new ParameterizedTypeReference<SpuDto>() {},
              createParamsMap("spuId", spuId.toString()));
      SparLog.info("GET SPU by id - Success response!");
      return Optional.of(spuDtoRes.getBody());
    } catch (HttpClientErrorException httpExc) {
      SparLog.error("GET SPU by ID from oracle - Response code error: {}", httpExc.getStatusCode());
    }

    return Optional.empty();
  }

  @Override
  public Optional<CodeDescriptionDto> getVegetationCode(String code) {
    String oracleApiUrl = String.format("%s/api/vegetation-codes/{code}", rootUri);
    SparLog.info("Starting {} - {} request to {}", PROVIDER, "getVegetationCode", oracleApiUrl);
    try {
      ResponseEntity<CodeDescriptionDto> response =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              CodeDescriptionDto.class,
              createParamsMap("code", code));
      SparLog.info("GET vegetation code from Oracle - Success response!");
      return Optional.ofNullable(response.getBody());
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET vegetation code from Oracle - Response code error: {}, {}",
          httpExc.getStatusCode(),
          httpExc.getMessage());
    }
    return Optional.empty();
  }

  @Override
  public List<OrgUnitDistrictDto> getAllDistrictOrgUnits() {
    String oracleApiUrl = String.format("%s/api/org-unit-districts", rootUri);
    SparLog.info(
        "Starting {} - {} request to {}", PROVIDER, "getAllDistrictOrgUnits", oracleApiUrl);
    try {
      ResponseEntity<List<OrgUnitDistrictDto>> response =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              new ParameterizedTypeReference<>() {
              });
      List<OrgUnitDistrictDto> list = response.getBody();
      int size = list == null ? 0 : list.size();
      SparLog.info("GET district org units from Oracle - Success response with size: {}!", size);
      return list == null ? List.of() : list;
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET district org units from Oracle - Response code error: {}, {}",
          httpExc.getStatusCode(),
          httpExc.getMessage());
      throw new ResponseStatusException(httpExc.getStatusCode(), httpExc.getMessage());
    }
  }

  @Override
  public List<CodeDescriptionDto> getAllValidFundingSources() {
    return getCodeDescriptions("/api/funding-sources", "funding sources");
  }

  /** Every seed coast area, expired ones included, so historical lots still print theirs. */
  @Override
  public List<CodeDescriptionDto> getAllSeedCoastAreas() {
    return getCodeDescriptions("/api/seed-coast-areas?includeExpired=true", "seed coast areas");
  }

  private List<CodeDescriptionDto> getCodeDescriptions(String path, String label) {
    String oracleApiUrl = rootUri + path;
    SparLog.info("Starting {} - GET {} request to {}", PROVIDER, label, oracleApiUrl);
    try {
      ResponseEntity<List<CodeDescriptionDto>> response =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              new ParameterizedTypeReference<>() {
              });
      List<CodeDescriptionDto> list = response.getBody();
      int size = list == null ? 0 : list.size();
      SparLog.info("GET {} from Oracle - Success response with size: {}!", label, size);
      return list == null ? List.of() : list;
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET {} from Oracle - Response code error: {}, {}",
          label,
          httpExc.getStatusCode(),
          httpExc.getMessage());
      throw new ResponseStatusException(httpExc.getStatusCode(), httpExc.getMessage());
    }
  }

  /**
   * Finds whether a seed plan zone is coast (C) or interior (I), as the legacy {@code
   * SPR_GET_SPZ_TYPE} function decides it.
   *
   * @param spzCode the seed plan zone code
   * @return the coast/interior code, or empty if oracle-api returned no body
   */
  @Override
  public Optional<String> getSpzCoastInteriorCode(String spzCode) {
    String oracleApiUrl =
        String.format("%s/api/seed-plan-zones/{code}/coast-interior", rootUri);
    SparLog.info(
        "Starting {} - {} request to {}", PROVIDER, "getSpzCoastInteriorCode", oracleApiUrl);
    try {
      ResponseEntity<SpzCoastInteriorDto> response =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              SpzCoastInteriorDto.class,
              createParamsMap("code", spzCode));
      SpzCoastInteriorDto body = response.getBody();
      SparLog.info("GET SPZ coast/interior from Oracle - Success response!");
      return Optional.ofNullable(body).map(SpzCoastInteriorDto::coastInteriorCode);
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET SPZ coast/interior from Oracle - Response code error: {}, {}",
          httpExc.getStatusCode(),
          httpExc.getMessage());
      throw new ResponseStatusException(httpExc.getStatusCode(), httpExc.getMessage());
    } catch (RestClientException restExc) {
      // 5xx responses and connection failures
      SparLog.error(
          "GET SPZ coast/interior from Oracle - Request failed: {}", restExc.getMessage());
      throw new OracleApiProviderException();
    }
  }

  /**
   * Gets a superior provenance by id, expired or not.
   *
   * @return the provenance, or empty when oracle-api has no provenance with that id
   */
  @Override
  public Optional<SuperiorProvenanceDto> getSuperiorProvenance(Integer provenanceId) {
    String oracleApiUrl = String.format("%s/api/superior-provenances/{provenanceId}", rootUri);
    SparLog.info(
        "Starting {} - {} request to {}", PROVIDER, "getSuperiorProvenance", oracleApiUrl);
    try {
      ResponseEntity<SuperiorProvenanceDto> response =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              SuperiorProvenanceDto.class,
              createParamsMap("provenanceId", String.valueOf(provenanceId)));
      SparLog.info("GET superior provenance from Oracle - Success response!");
      return Optional.ofNullable(response.getBody());
    } catch (HttpClientErrorException.NotFound notFound) {
      SparLog.warn("GET superior provenance from Oracle - Provenance {} not found", provenanceId);
      return Optional.empty();
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET superior provenance from Oracle - Response code error: {}, {}",
          httpExc.getStatusCode(),
          httpExc.getMessage());
      throw new ResponseStatusException(httpExc.getStatusCode(), httpExc.getMessage());
    } catch (RestClientException restExc) {
      // 5xx responses and connection failures
      SparLog.error(
          "GET superior provenance from Oracle - Request failed: {}", restExc.getMessage());
      throw new OracleApiProviderException();
    }
  }

  /**
   * Searches transfer limits, also returning rows whose species, superior provenance flag or seed
   * plan zone is null ("applies to all"). Rows with values come before rows with nulls.
   *
   * @return matching transfer limits, possibly empty
   */
  @Override
  public List<TransferLimitDto> searchTransferLimits(
      String vegCode,
      String geneticClass,
      Boolean superiorProvenance,
      String coastInteriorCode,
      String spzCode,
      Integer latitudeDeg) {
    String oracleApiUrl =
        String.format(
            "%s/api/transfer-limits?vegetationCode={vegCode}&geneticClassCode={geneticClass}"
                + "&superiorProvenance={superiorProvenance}"
                + "&coastInteriorCode={coastInteriorCode}&seedPlanZoneCode={spzCode}"
                + "&latitudeDeg={latitudeDeg}&includeNullMatches=true",
            rootUri);
    SparLog.info("Starting {} - {} request to {}", PROVIDER, "searchTransferLimits", oracleApiUrl);
    try {
      ResponseEntity<List<TransferLimitDto>> response =
          restTemplate.exchange(
              oracleApiUrl,
              HttpMethod.GET,
              new HttpEntity<>(addHttpHeaders()),
              new ParameterizedTypeReference<List<TransferLimitDto>>() {},
              createParamsMap(
                  "vegCode", vegCode,
                  "geneticClass", geneticClass,
                  "superiorProvenance", String.valueOf(superiorProvenance),
                  "coastInteriorCode", coastInteriorCode,
                  "spzCode", spzCode,
                  "latitudeDeg", String.valueOf(latitudeDeg)));
      List<TransferLimitDto> list = response.getBody();
      int size = list == null ? 0 : list.size();
      SparLog.info("GET transfer limits from Oracle - Success response with size: {}!", size);
      return list == null ? List.of() : list;
    } catch (HttpClientErrorException httpExc) {
      SparLog.error(
          "GET transfer limits from Oracle - Response code error: {}, {}",
          httpExc.getStatusCode(),
          httpExc.getMessage());
      throw new ResponseStatusException(httpExc.getStatusCode(), httpExc.getMessage());
    } catch (RestClientException restExc) {
      // 5xx responses and connection failures
      SparLog.error("GET transfer limits from Oracle - Request failed: {}", restExc.getMessage());
      throw new OracleApiProviderException();
    }
  }
}
