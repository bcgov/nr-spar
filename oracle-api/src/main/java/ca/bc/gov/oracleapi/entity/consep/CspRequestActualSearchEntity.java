package ca.bc.gov.oracleapi.entity.consep;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Entity;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.Subselect;
import org.hibernate.annotations.Synchronize;

/** CSP request search rows with actual completion dates. */
@Entity
@Immutable
@Subselect(CspRequestSearchColumns.SELECT_WITH_ROW_KEY + "CONSEP.CNS10SEEDACT v")
@Synchronize("CONSEP.CNS10SEEDACT")
@Schema(description = "A CSP request seedlot with actual completion dates (CNS10SEEDACT view)")
public class CspRequestActualSearchEntity extends CspRequestSearchColumns {}
