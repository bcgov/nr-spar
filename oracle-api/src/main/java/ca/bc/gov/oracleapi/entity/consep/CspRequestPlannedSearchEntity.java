package ca.bc.gov.oracleapi.entity.consep;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Entity;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.Subselect;
import org.hibernate.annotations.Synchronize;

/** CSP request search rows with planned completion dates. */
@Entity
@Immutable
@Subselect(CspRequestSearchColumns.SELECT_WITH_ROW_KEY + "CONSEP.CNS10SEEDPLN v")
@Synchronize("CONSEP.CNS10SEEDPLN")
@Schema(description = "A CSP request seedlot with planned completion dates (CNS10SEEDPLN view)")
public class CspRequestPlannedSearchEntity extends CspRequestSearchColumns {}
