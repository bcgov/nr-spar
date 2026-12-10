package ca.bc.gov.backendstartapi.entity.audit;

import ca.bc.gov.backendstartapi.security.UserAuthenticationHelper;
import ca.bc.gov.backendstartapi.security.UserInfo;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Fills in each new {@link AuditRevision}: the logged-in user and a UTC timestamp.
 *
 * <p>Envers creates this class itself through its no-argument constructor, so it reads the user
 * from Spring Security's context directly rather than through an injected service.
 */
public class AuditRevisionListener implements org.hibernate.envers.RevisionListener {

  private final UserAuthenticationHelper userAuthenticationHelper = new UserAuthenticationHelper();

  @Override
  public void newRevision(Object revisionEntity) {
    AuditRevision revision = (AuditRevision) revisionEntity;
    // Envers sets the timestamp in the JVM's zone; entity audit columns are UTC.
    revision.setRevisionTimestamp(LocalDateTime.now(Clock.systemUTC()));
    revision.setUserId(currentUserId());
  }

  private String currentUserId() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null) {
      return null;
    }
    return userAuthenticationHelper.getUserInfo().map(UserInfo::id).orElse(null);
  }
}
