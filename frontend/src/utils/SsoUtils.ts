const PROD_ISSUER_HOST = 'loginproxy.gov.bc.ca';

/**
 * The sign-out URL that ends both sessions. BCeID signs in through Siteminder, which keeps its
 * own session after Keycloak's ends, so the next sign-in on a shared machine would skip the
 * password prompt. Siteminder's logoff runs first, then returns to Keycloak's end-session
 * endpoint (the SSO team's "SiteMinder chained logout"). Prod realms use logon7, the rest
 * logontest7.
 */
export const buildChainedLogoutUrl = (
  issuer: string,
  endSessionEndpoint: string,
  clientId: string,
  postLogoutRedirectUri: string,
  idToken?: string
): string => {
  const endSession = new URL(endSessionEndpoint);
  endSession.searchParams.set('client_id', clientId);
  endSession.searchParams.set('post_logout_redirect_uri', postLogoutRedirectUri);
  if (idToken) {
    endSession.searchParams.set('id_token_hint', idToken);
  }
  const siteminder = new URL(issuer).hostname === PROD_ISSUER_HOST
    ? 'https://logon7.gov.bc.ca'
    : 'https://logontest7.gov.bc.ca';
  return `${siteminder}/clp-cgi/logoff.cgi?retnow=1&returl=${encodeURIComponent(endSession.href)}`;
};
