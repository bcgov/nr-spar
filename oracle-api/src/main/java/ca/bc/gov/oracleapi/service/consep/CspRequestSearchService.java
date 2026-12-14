package ca.bc.gov.oracleapi.service.consep;

import ca.bc.gov.oracleapi.dto.consep.CspRequestSearchResponseDto;
import ca.bc.gov.oracleapi.dto.consep.CspRequestView;
import ca.bc.gov.oracleapi.entity.consep.CspRequestActualSearchEntity;
import ca.bc.gov.oracleapi.entity.consep.CspRequestOwnerSearchEntity;
import ca.bc.gov.oracleapi.entity.consep.CspRequestPlannedSearchEntity;
import ca.bc.gov.oracleapi.entity.consep.CspRequestSearchColumns;
import ca.bc.gov.oracleapi.mapper.CspRequestSearchMapper;
import ca.bc.gov.oracleapi.repository.consep.CspRequestActualSearchRepository;
import ca.bc.gov.oracleapi.repository.consep.CspRequestOwnerSearchRepository;
import ca.bc.gov.oracleapi.repository.consep.CspRequestPlannedSearchRepository;
import ca.bc.gov.oracleapi.search.PageResponse;
import ca.bc.gov.oracleapi.search.SearchRequest;
import ca.bc.gov.oracleapi.search.SearchSchema;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Standard paginated search over cone and seed processing (CSP) requests. The view decides
 * whether dates are planned or actual, and whether rows are per request or per original owner.
 */
@Service
@RequiredArgsConstructor
public class CspRequestSearchService {

  private final CspRequestPlannedSearchRepository plannedRepository;
  private final CspRequestActualSearchRepository actualRepository;
  private final CspRequestOwnerSearchRepository ownerRepository;
  private final SearchSchema<CspRequestPlannedSearchEntity> plannedSchema;
  private final SearchSchema<CspRequestActualSearchEntity> actualSchema;
  private final SearchSchema<CspRequestOwnerSearchEntity> ownerSchema;
  private final CspRequestSearchMapper cspRequestSearchMapper;

  /**
   * Runs a search.
   *
   * @param view which view to search
   * @param request filter, sort and paging
   * @return one page of results
   */
  @Transactional(readOnly = true)
  public PageResponse<CspRequestSearchResponseDto> search(
      CspRequestView view, SearchRequest request) {
    Page<? extends CspRequestSearchColumns> page =
        switch (view) {
          case PLANNED -> find(plannedSchema, plannedRepository, request);
          case ACTUAL -> find(actualSchema, actualRepository, request);
          case OWNERS -> find(ownerSchema, ownerRepository, request);
        };
    return PageResponse.from(page.map(cspRequestSearchMapper::toDto));
  }

  private static <E extends CspRequestSearchColumns> Page<E> find(
      SearchSchema<E> schema, JpaSpecificationExecutor<E> repository, SearchRequest request) {
    return schema.find(repository, request);
  }
}
