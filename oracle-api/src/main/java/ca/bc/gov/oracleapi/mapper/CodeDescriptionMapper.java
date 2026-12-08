package ca.bc.gov.oracleapi.mapper;

import ca.bc.gov.oracleapi.dto.CodeDescriptionDto;
import ca.bc.gov.oracleapi.entity.SeedCoastAreaCodeEntity;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * Maps code-table entities to {@link CodeDescriptionDto}.
 *
 * <p>Fields map by name. An unmapped DTO field fails the build, so a field added to the DTO can't
 * silently come back null.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CodeDescriptionMapper {

  CodeDescriptionDto toDto(SeedCoastAreaCodeEntity entity);

  List<CodeDescriptionDto> toDtos(List<SeedCoastAreaCodeEntity> entities);
}
