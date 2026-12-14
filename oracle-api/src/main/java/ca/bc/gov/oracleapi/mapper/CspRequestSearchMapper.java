package ca.bc.gov.oracleapi.mapper;

import ca.bc.gov.oracleapi.dto.consep.CspRequestSearchResponseDto;
import ca.bc.gov.oracleapi.entity.consep.CspRequestSearchColumns;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * Maps CSP request search rows (any of the three views) to their response DTO. Every DTO field
 * matches an entity field by name; a DTO field without a source fails the build.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CspRequestSearchMapper {

  CspRequestSearchResponseDto toDto(CspRequestSearchColumns entity);
}
