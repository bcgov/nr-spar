package ca.bc.gov.backendstartapi.repository;

import ca.bc.gov.backendstartapi.entity.seedlot.SeedlotOverride;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * The repository for {@link SeedlotOverride}. Overrides are written by {@link
 * ca.bc.gov.backendstartapi.service.SeedlotOverrideService}.
 */
public interface SeedlotOverrideRepository extends JpaRepository<SeedlotOverride, UUID> {

  /** Fetches all overrides for a seedlot, eagerly joining {@code overrideType}. */
  @Query(
      "SELECT so FROM SeedlotOverride so "
          + "JOIN FETCH so.overrideType "
          + "WHERE so.seedlot.id = :seedlotNumber")
  List<SeedlotOverride> findAllBySeedlot_id(@Param("seedlotNumber") String seedlotNumber);
}
