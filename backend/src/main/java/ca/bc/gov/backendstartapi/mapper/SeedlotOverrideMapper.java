package ca.bc.gov.backendstartapi.mapper;

import ca.bc.gov.backendstartapi.dto.SeedlotOverrideDto;
import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotOverride;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/** Maps {@link SeedlotOverride} to {@link SeedlotOverrideDto}. */
@Mapper(
    componentModel = "spring",
    unmappedTargetPolicy = ReportingPolicy.ERROR,
    unmappedSourcePolicy = ReportingPolicy.IGNORE)
public interface SeedlotOverrideMapper {

  @Mapping(target = "overrideTypeCode", source = "overrideType.overrideTypeCode")
  @Mapping(target = "overrideTypeDescription", source = "overrideType.description")
  SeedlotOverrideDto toDto(SeedlotOverride override);
}
