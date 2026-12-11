package ca.bc.gov.backendstartapi.entity.seedlot;

import ca.bc.gov.backendstartapi.entity.SeedlotOverrideTypeEntity;
import ca.bc.gov.backendstartapi.entity.embeddable.AuditInformation;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.io.Serializable;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.Audited;
import org.hibernate.envers.RelationTargetAuditMode;

/**
 * An override accepted for a seedlot, at most one per type. Written by {@link
 * ca.bc.gov.backendstartapi.service.SeedlotOverrideService}, which updates a changed override in
 * place rather than adding a second row of the same type; the database enforces the same rule
 * with {@code seedlot_override_type_uk}. Overrides are never copied with a seedlot.
 *
 * <p>Every insert, update and delete is recorded by Envers in {@code spar.seedlot_override_audit},
 * in the same transaction, with the revision ({@code spar.audit_revision}) saying when and by whom.
 * The seedlot and type are kept there as their codes only, since neither is audited.
 */
@Entity
@Audited
@Table(
    name = "seedlot_override",
    uniqueConstraints =
        @UniqueConstraint(
            name = "seedlot_override_type_uk",
            columnNames = {"seedlot_number", "override_type_code"}))
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@RequiredArgsConstructor
public class SeedlotOverride implements Serializable {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id")
  @Setter(AccessLevel.NONE)
  private UUID id;

  @JoinColumn(name = "seedlot_number", updatable = false, nullable = false)
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
  @NonNull
  private Seedlot seedlot;

  @JoinColumn(name = "override_type_code", nullable = false)
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
  @NonNull
  private SeedlotOverrideTypeEntity overrideType;

  @Column(name = "override_comment", length = 2000, nullable = false)
  @NonNull
  private String overrideComment;

  @Embedded @NonNull private AuditInformation auditInformation;

  @Column(name = "revision_count", nullable = false)
  @Version
  @Setter(AccessLevel.NONE)
  private int revisionCount;
}
