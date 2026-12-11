package ca.bc.gov.backendstartapi.entity.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

/**
 * One Envers revision: a committed transaction that changed at least one {@code @Audited} entity.
 * Every history row ({@code spar.*_audit}) points here through {@code revision_id}, which says when
 * the change was made and by whom.
 */
@Entity
@Table(name = "audit_revision")
@RevisionEntity(AuditRevisionListener.class)
@Getter
@Setter
@NoArgsConstructor
public class AuditRevision {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @RevisionNumber
  @Column(name = "id")
  private Long id;

  /** When the transaction committed, in UTC like the entities' audit timestamps. */
  @RevisionTimestamp
  @Column(name = "revision_timestamp", nullable = false)
  private LocalDateTime revisionTimestamp;

  /** The user who made the change, or null when no user was logged in (e.g. a scheduled job). */
  @Column(name = "user_id", length = 30)
  private String userId;
}
