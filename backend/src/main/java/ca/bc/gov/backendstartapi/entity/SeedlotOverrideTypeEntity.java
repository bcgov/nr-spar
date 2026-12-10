package ca.bc.gov.backendstartapi.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/** Entity for the list of seedlot override types (BEC, RSC, SLC). */
@Entity
@NoArgsConstructor
@Table(name = "seedlot_override_type_list")
@Getter
@Setter
@ToString
public class SeedlotOverrideTypeEntity extends CodeDescriptionEntity {
  @Id
  @Column(name = "override_type_code", length = 3)
  private String overrideTypeCode;
}
