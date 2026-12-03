import { buildChainedLogoutUrl } from '../../utils/SsoUtils';

const endSession = (issuer: string) => `${issuer}/protocol/openid-connect/logout`;
const TEST = 'https://test.loginproxy.gov.bc.ca/auth/realms/standard';
const PROD = 'https://loginproxy.gov.bc.ca/auth/realms/standard';

describe('buildChainedLogoutUrl', () => {
  it('logs off Siteminder first, then returns to the Keycloak end-session endpoint', () => {
    const url = new URL(buildChainedLogoutUrl(TEST, endSession(TEST), 'spar', 'https://spar.example', 'id.token'));
    expect(`${url.origin}${url.pathname}`).toBe('https://logontest7.gov.bc.ca/clp-cgi/logoff.cgi');
    expect(url.searchParams.get('retnow')).toBe('1');
    const returl = new URL(url.searchParams.get('returl')!);
    expect(`${returl.origin}${returl.pathname}`).toBe(endSession(TEST).replace(/\?.*/, ''));
    expect(returl.searchParams.get('id_token_hint')).toBe('id.token');
    expect(returl.searchParams.get('client_id')).toBe('spar');
    expect(returl.searchParams.get('post_logout_redirect_uri')).toBe('https://spar.example');
  });

  it('uses the prod Siteminder only for the prod realm', () => {
    expect(buildChainedLogoutUrl(PROD, endSession(PROD), 'spar', 'https://spar.example'))
      .toMatch(/^https:\/\/logon7\.gov\.bc\.ca\/clp-cgi\/logoff\.cgi\?/);
  });

  it('omits the id token hint when there is none', () => {
    const url = new URL(buildChainedLogoutUrl(TEST, endSession(TEST), 'spar', 'https://spar.example'));
    expect(new URL(url.searchParams.get('returl')!).searchParams.has('id_token_hint')).toBe(false);
  });
});
