import React from 'react';
import { render, screen } from '@testing-library/react';
import ActivityHistory from '../../components/ActivityHistory';
import History from '../../types/History';

const ActivityHistoryItems: History = {
  id: 12345,
  steps: [
    {
      step: 5, status: 'current', description: 'Complete the step 4', date: '2022-12-24'
    },
    {
      step: 4, status: 'complete', description: 'Complete the step 3', date: '2022-11-10'
    },
    {
      step: 3, status: 'complete', description: 'Complete the step 2', date: '2022-10-05'
    },
    {
      step: 2, status: 'complete', description: 'Start the registration progress', date: '2022-09-01'
    }
  ]
};

describe('Activity History component', () => {
  it('should render seedlot number and steps correctly', () => {
    render(
      <ActivityHistory
        history={ActivityHistoryItems}
      />
    );

    expect(screen.getByText('Seedlot 12345')).toBeInTheDocument();
    expect(screen.getByText('Complete the step 4')).toBeInTheDocument();
    expect(screen.getByText('Complete the step 3')).toBeInTheDocument();
    expect(screen.getByText('Complete the step 2')).toBeInTheDocument();
    expect(screen.getByText('Start the registration progress')).toBeInTheDocument();
  });
});
