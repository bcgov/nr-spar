package ca.bc.gov.oracleapi.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.bc.gov.oracleapi.dto.CodeDescriptionDto;
import ca.bc.gov.oracleapi.entity.SeedCoastAreaCodeEntity;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class CodeDescriptionMapperTest {

  private final CodeDescriptionMapper mapper = Mappers.getMapper(CodeDescriptionMapper.class);

  @Test
  @DisplayName("a seed coast area maps every field")
  void toDto_seedCoastArea_mapsAllFields() {
    SeedCoastAreaCodeEntity entity = new SeedCoastAreaCodeEntity();
    entity.setCode("X");
    entity.setDescription("Expired area");
    entity.setEffectiveDate(LocalDate.of(2002, 1, 1));
    entity.setExpiryDate(LocalDate.of(2022, 9, 30));

    assertEquals(
        new CodeDescriptionDto(
            "X", "Expired area", LocalDate.of(2002, 1, 1), LocalDate.of(2022, 9, 30)),
        mapper.toDto(entity));
  }

  @Test
  @DisplayName("lists keep their order, and null maps to null")
  void toDtos_keepsOrderAndHandlesNull() {
    SeedCoastAreaCodeEntity north = new SeedCoastAreaCodeEntity();
    north.setCode("N");
    SeedCoastAreaCodeEntity south = new SeedCoastAreaCodeEntity();
    south.setCode("S");

    assertEquals(
        List.of("N", "S"),
        mapper.toDtos(List.of(north, south)).stream().map(CodeDescriptionDto::code).toList());
    assertTrue(mapper.toDtos(List.of()).isEmpty());
    assertNull(mapper.toDto(null));
    assertNull(mapper.toDtos(null));
  }
}
