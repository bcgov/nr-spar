package ca.bc.gov.backendstartapi.repository;

import ca.bc.gov.backendstartapi.entity.SeedlotOverrideTypeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link SeedlotOverrideTypeEntity}. */
public interface SeedlotOverrideTypeRepository
    extends JpaRepository<SeedlotOverrideTypeEntity, String> {}
