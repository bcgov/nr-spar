/* eslint-disable no-undef */
import React from 'react';
import { BrowserRouter } from 'react-router-dom';
import { render } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import Landing from '../../views/Landing';
import {
  describe, it, expect, vi, beforeEach, afterEach
} from 'vitest';
import AuthContext, { AuthContextData } from '../../contexts/AuthContext';
import authContextMock from '../__mocks__/authContextMock';

const renderLanding = () => render(
  <QueryClientProvider client={new QueryClient()}>
    <AuthContext.Provider value={authContextMock as unknown as AuthContextData}>
      <BrowserRouter>
        <Landing />
      </BrowserRouter>
    </AuthContext.Provider>
  </QueryClientProvider>
);

describe('Landing component test', () => {
  beforeEach(() => {
    // Landing polls dependency health checks; keep them off the network.
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response());
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('should have the correct title', () => {
    const { getByTestId } = renderLanding();

    const content = {
      title: 'Welcome to SPAR',
      subtitle: 'Seed Planning and Registry Application',
      description: 'Register and store your seed and meet '
        + 'your annual reforestation needs using SPAR',
      idir_btn: 'Login with IDIR',
      bceid_btn: 'Login with Business BCeID'
    };

    expect(getByTestId('landing-title').textContent).toBe(content.title);
    expect(getByTestId('landing-subtitle').textContent).toBe(content.subtitle);
    expect(getByTestId('landing-desc').textContent).toBe(content.description);
    expect(getByTestId('landing-button__idir').textContent).toBe(content.idir_btn);
    expect(getByTestId('landing-button__bceid').textContent).toBe(content.bceid_btn);
  });

  it('should match the snapshot', () => {
    const { asFragment } = renderLanding();

    expect(asFragment()).toMatchSnapshot();
  });
});
