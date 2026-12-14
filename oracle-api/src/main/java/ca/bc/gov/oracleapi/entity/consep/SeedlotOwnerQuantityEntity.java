package ca.bc.gov.oracleapi.entity.consep;

import ca.bc.gov.oracleapi.entity.consep.idclass.SeedlotOwnerQuantityId;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** The owners of a seedlot and their original share (CNS_T_SEEDLOT_OWN_QTY view). */
@Getter
@Setter
@Entity
@Table(name = "CNS_T_SEEDLOT_OWN_QTY", schema = "CONSEP")
@Schema(description = "An owner of a seedlot and the share they originally owned")
public class SeedlotOwnerQuantityEntity {
  @EmbeddedId
  private SeedlotOwnerQuantityId id;

  @Column(name = "ORIGINAL_PCT_OWNED")
  private Integer originalPctOwned;

  @Column(name = "SPAR_FUND_SRCE_ST", length = 3)
  private String sparFundSrceSt;
}
