package ca.bc.gov.oracleapi.entity.consep;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Entity;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.Subselect;
import org.hibernate.annotations.Synchronize;

/**
 * CSP request search rows, one per original owner of the seedlot. Quantities are prorated by the
 * owner's original percentage, the request agency columns hold the owner, and dates are actual.
 */
@Entity
@Immutable
@Subselect(CspRequestSearchColumns.SELECT_WITH_ROW_KEY + "CONSEP.CNS10SEEDACT_OWNERS v")
@Synchronize("CONSEP.CNS10SEEDACT_OWNERS")
@Schema(description = "A CSP request seedlot per original owner (CNS10SEEDACT_OWNERS view)")
public class CspRequestOwnerSearchEntity extends CspRequestSearchColumns {}
