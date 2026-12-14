package ca.bc.gov.oracleapi.entity.consep.idclass;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Identifies one owner of a seedlot. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@Embeddable
public class SeedlotOwnerQuantityId implements Serializable {
  @Column(name = "SEEDLOT_NUMBER", length = 5)
  private String seedlotNumber;

  @Column(name = "CLIENT_NUMBER", length = 8)
  private String clientNumber;

  @Column(name = "CLIENT_LOCN_CODE", length = 2)
  private String clientLocnCode;
}
