package ca.bc.gov.backendstartapi.security;

import ca.bc.gov.backendstartapi.config.SparLog;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/** This class contains helper methods to retrieved authenticated user. */
@Component
@RequiredArgsConstructor
public class UserAuthenticationHelper {

  /**
   * Get the logged user information.
   *
   * @return An Optional of {@link UserInfo} with all information from JWT token, if logged in or
   *     empty Optional otherwise.
   */
  public Optional<UserInfo> getUserInfo() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    // Null outside a request (scheduled jobs, startup, Envers revisions with no user).
    if (authentication != null && authentication.isAuthenticated()) {
      if (authentication.getPrincipal() instanceof Jwt jwtPrincipal) {
        // Provider IDIR or BCeID & username. IDIR-MFA reports itself as azureidir.
        IdentityProvider provider =
            IdentityProvider.fromClaim(jwtPrincipal.getClaimAsString("identity_provider"))
                .orElseThrow();
        boolean isIdirProvider = provider == IdentityProvider.IDIR;
        String idpUsername =
            jwtPrincipal.getClaimAsString(isIdirProvider ? "idir_username" : "bceid_username");

        // User name
        String displayName = jwtPrincipal.getClaimAsString("display_name");
        String firstName = "";
        String lastName = "";

        // Usually only IDIR contains comma.
        if (displayName.contains(",")) {
          String[] parts = displayName.split(",");
          firstName = parts[1].trim();

          // Remove WLRS:EX or any additional info
          if (firstName.contains(" ")) {
            firstName = firstName.split(" ")[0].trim();
          }

          lastName = parts[0].trim();
          // Remove 'de' or other starting characteres before space
          if (lastName.contains(" ")) {
            lastName = lastName.split(" ")[1].trim();
          }
        } else if (displayName.contains(" ")) {
          // Usually BCeID contains space. E.g.: NRS Load Test-3
          int indexFirstSpace = displayName.indexOf(' ');
          firstName = displayName.substring(0, indexFirstSpace);
          lastName = displayName.substring(indexFirstSpace).trim();
        }

        // User id {IDIR@USERNAME}. Stored in audit columns and used to find a user's own
        // seedlots, favourites and saved searches, so it must not change with the provider alias.
        String cappedUsername = idpUsername.toUpperCase();
        String cappedProvider = provider.getClaimName().toUpperCase();
        String userId = String.format("%s@%s", cappedProvider, cappedUsername);

        // Email will be empty, until next FAM release
        String email = jwtPrincipal.getClaimAsString("email");

        if (userId.length() > 30) {
          String newUserId = userId.substring(0, 30);
          SparLog.warn("UserId length bigger than 30. Cutting off. {} to {}", userId, newUserId);
          userId = newUserId;
        }

        UserInfo userInfo =
            new UserInfo(
                userId,
                firstName,
                lastName,
                email,
                displayName,
                isIdirProvider ? idpUsername : null,
                isIdirProvider ? null : idpUsername,
                provider,
                JwtSecurityUtil.getUserRolesFromJwt(jwtPrincipal),
                JwtSecurityUtil.getClientIdsFromJwt(jwtPrincipal),
                jwtPrincipal.getTokenValue());

        return Optional.of(userInfo);
      }
    }

    SparLog.info("User not authenticated!");

    return Optional.empty();
  }
}
