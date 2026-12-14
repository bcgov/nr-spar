package ca.bc.gov.oracleapi.repository.consep;

import ca.bc.gov.oracleapi.entity.consep.CspRequestSearchColumns;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.NoRepositoryBean;

/**
 * Read access shared by the CSP request search views.
 *
 * @param <E> the view entity
 */
@NoRepositoryBean
public interface CspRequestSearchRepository<E extends CspRequestSearchColumns>
    extends JpaRepository<E, String>, JpaSpecificationExecutor<E> {}
