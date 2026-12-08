import React from 'react';
import { BrowserRouter } from 'react-router-dom';
import { render } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import BCHeader from '../../components/BCHeader';
import { ThemePreference } from '../../utils/ThemePreference';
import {
  describe, it, expect, vi
} from 'vitest';
import AuthContext, { AuthContextData } from '../../contexts/AuthContext';
import authContextMock from '../__mocks__/authContextMock';

// The header shows the app version and zone from env, which differ between
// machines and CI; pin an empty env so the snapshot is the same everywhere.
vi.mock('../../env', () => ({ env: {} }));

const headerAuthContext = {
  ...authContextMock,
  user: {
    displayName: 'Test User',
    email: 'test.user@example.com',
    firstName: 'Test',
    lastName: 'User',
    providerUsername: 'IDIR\\TUSER',
    name: 'Test User',
    // No roles, so the organization panel makes no requests.
    clientRoles: [],
    provider: 'idir',
    jwtToken: 'anything',
    userId: 'IDIR\\TUSER'
  },
  // A client name keeps UserButton from fetching it.
  selectedClientRoles: { clientId: '00012797', roles: [], clientName: 'Test Client' }
} as unknown as AuthContextData;

const withProviders = (children: React.ReactNode) => (
  <QueryClientProvider client={new QueryClient()}>
    <AuthContext.Provider value={headerAuthContext}>
      <BrowserRouter>
        {children}
      </BrowserRouter>
    </AuthContext.Provider>
  </QueryClientProvider>
);

describe('the Header component', () => {
  it('should have the correct title', () => {
    const { getByTestId } = render(
      withProviders(
        <ThemePreference>
          <BCHeader />
        </ThemePreference>
      )
    );

    expect(getByTestId('header-name').textContent).toBe('SPAR Seed Planning and Registry System');
  });

  it('should match the snapshot', () => {
    const { asFragment } = render(withProviders(<BCHeader />));
    expect(asFragment()).toMatchSnapshot();
  });
});
