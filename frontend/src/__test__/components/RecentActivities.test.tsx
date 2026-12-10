import React from 'react';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import RecentActivities from '../../components/RecentActivities';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';

const renderRecentActivities = () => render(
  <BrowserRouter>
    <QueryClientProvider client={new QueryClient()}>
      <RecentActivities />
    </QueryClientProvider>
  </BrowserRouter>
);

// Both lists are placeholders that always resolve empty.
describe('Recent Activities component', () => {
  it('should render the title', () => {
    renderRecentActivities();

    expect(screen.getByRole('heading', { level: 2, name: 'My recent activities' }))
      .toBeInTheDocument();
  });

  it('should show each tab\'s empty state when clicked', async () => {
    renderRecentActivities();

    const tabs = screen.getAllByRole('tab');
    expect(tabs[0].textContent).toEqual('Requests');
    expect(tabs[1].textContent).toEqual('Files & Docs');

    await waitFor(() => {
      expect(screen.getByRole('tabpanel'))
        .toHaveTextContent('There is no activity to show yet!');
    });

    fireEvent.click(tabs[1]);
    await waitFor(() => {
      expect(screen.getByRole('tabpanel'))
        .toHaveTextContent('There is no files & docs to show yet!');
    });
  });
});
