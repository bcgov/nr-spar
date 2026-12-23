import React from 'react';
import {
  render, screen, fireEvent, waitFor
} from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import GerminationContent from '../../../views/CONSEP/TestingActivities/GerminationContent';
import { getGerminationTestHeader, getGermCounts } from '../../../api-service/consep/germinationTestAPI';
import { searchTestingActivities } from '../../../api-service/consep/searchTestingActivitiesAPI';

vi.mock('../../../components/PageTitle', () => ({
  default: ({ title }: { title: string }) => <h1>{title}</h1>
}));

const putMock = vi.fn().mockResolvedValue({ updateTimestamp: '2026-01-02T00:00:00' });
const acceptMock = vi.fn().mockResolvedValue({});
const calcMock = vi.fn().mockResolvedValue({
  riaSkey: 123,
  activityTypeCd: 'G10',
  testCategoryCd: 'QA',
  testCompleteInd: 0,
  acceptResultInd: 0,
  germinatorEntry: '2024-10-31',
  dayZero: '2024-10-31',
  requestId: 'TST20170140',
  seedlotNumber: '07080',
  vegetationState: 'SX',
  germinationPct: 91,
  germinationValue: 48,
  peakValueGrmPct: 78,
  peakValueNoDays: 7
});
const patchMock = vi.fn((_riaKey: string, payload: Record<string, unknown>) => Promise.resolve({
  riaSkey: 123,
  activityTypeCd: 'G10',
  testCategoryCd: 'QA',
  actualBeginDtTm: payload.actualBeginDateTime
}));
vi.mock('../../../api-service/consep/germinationTestAPI', () => ({
  getGerminationTestHeader: vi.fn().mockResolvedValue({
    riaSkey: 123,
    activityTypeCd: 'G10',
    testCategoryCd: 'QA',
    testCompleteInd: 0,
    acceptResultInd: 0,
    germinatorEntry: '2024-10-31',
    dayZero: '2024-10-31',
    requestId: 'TST20170140',
    seedlotNumber: '07080',
    vegetationState: 'SX'
  }),
  getGermCounts: vi.fn(() => Promise.reject(
    Object.assign(new Error('Not found'), { response: { status: 404 } })
  )),
  getTestReplicates: () => Promise.resolve([]),
  putGermCounts: (...args: unknown[]) => putMock(...args),
  calculateGerminationMetrics: (...args: unknown[]) => calcMock(...args),
  updateRepAccepted: (...args: unknown[]) => acceptMock(...args),
  patchGerminationTest: (riaKey: string, payload: Record<string, unknown>) => (
    patchMock(riaKey, payload)
  )
}));

vi.mock('../../../api-service/consep/drybackAPI', () => ({
  getDryback: () => new Promise(() => {}),
  putDryback: vi.fn()
}));

vi.mock('../../../api-service/consep/searchTestingActivitiesAPI', () => ({
  searchTestingActivities: vi.fn().mockResolvedValue({
    content: [],
    totalElements: 0,
    totalPages: 0,
    pageNumber: 0,
    pageSize: 10
  })
}));

vi.mock('react-router-dom', async (orig) => ({
  ...(await orig<typeof import('react-router-dom')>()),
  useParams: () => ({ riaKey: '123' })
}));

const renderView = () => render(
  <BrowserRouter>
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <GerminationContent />
    </QueryClientProvider>
  </BrowserRouter>
);

/**
 * Arriving at an empty count-date column fills today's date; arriving again,
 * now that it holds one, opens the calendar. Setting a specific date is
 * therefore two arrivals.
 */
const setCountDate = (slotIndex: number, value: string) => {
  fireEvent.click(screen.getByTestId(`germ-date-trigger-${slotIndex}`));
  if (!screen.queryByTestId(`germ-date-${slotIndex}`)) {
    fireEvent.click(screen.getByTestId(`germ-date-trigger-${slotIndex}`));
  }
  fireEvent.change(screen.getByTestId(`germ-date-${slotIndex}`), { target: { value } });
};

describe('GerminationContent', () => {
  beforeEach(() => {
    putMock.mockClear();
    patchMock.mockClear();
    calcMock.mockClear();
    acceptMock.mockClear();
  });

  it('Calc fills GV and PV from the calculated header (#2756)', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);
    expect(screen.getByLabelText('GV')).toHaveValue('');
    expect(screen.getByLabelText('PV')).toHaveValue('');

    fireEvent.click(screen.getByRole('button', { name: 'Calc' }));

    await waitFor(() => expect(calcMock).toHaveBeenCalledWith('123'));
    await waitFor(() => expect(screen.getByLabelText('GV')).toHaveValue('48'));
    expect(screen.getByLabelText('PV')).toHaveValue('78/7');
  });

  const headerWith = (status: {
    testCompleteInd?: number; acceptResultInd?: number; repsOutOfTolerance?: string
  }) => ({
    riaSkey: 123,
    activityTypeCd: 'G10',
    testCategoryCd: 'QA',
    germinatorEntry: '2024-10-31',
    dayZero: '2024-10-31',
    requestId: 'TST20170140',
    seedlotNumber: '07080',
    vegetationState: 'SX',
    testCompleteInd: 0,
    acceptResultInd: 0,
    ...status
  });

  it('a completed test still recalculates and toggles replicate Accept (#2756)', async () => {
    vi.mocked(getGerminationTestHeader).mockResolvedValueOnce(
      headerWith({ testCompleteInd: -1, acceptResultInd: 0 })
    );
    renderView();
    await screen.findByText(/Germination test result/i);

    const acc2 = await screen.findByTestId('germ-acc-2');
    expect(acc2).toBeEnabled();
    expect(screen.getByTestId('germ-date-trigger-1')).toBeDisabled();
    fireEvent.click(acc2);
    await waitFor(() => expect(acceptMock).toHaveBeenCalledWith('123', 2, 0));
    await waitFor(() => expect(screen.getByTestId('germ-acc-2')).not.toBeChecked());

    const calc = screen.getByRole('button', { name: 'Calc' });
    expect(calc).toBeEnabled();
    fireEvent.click(calc);
    await waitFor(() => expect(calcMock).toHaveBeenCalledWith('123'));
    await waitFor(() => expect(screen.getByLabelText('GV')).toHaveValue('48'));
    // The new header must not rehydrate the stale cached replicates over the change.
    expect(screen.getByTestId('germ-acc-2')).not.toBeChecked();
    expect(putMock).not.toHaveBeenCalled();
  });

  it('a locked legacy test with a count before its begin date still calculates, and warns about day 0 (PR #2890 review)', async () => {
    vi.mocked(getGerminationTestHeader).mockResolvedValueOnce({
      ...headerWith({ testCompleteInd: -1, acceptResultInd: 0 }),
      actualBeginDtTm: '2024-11-01T08:00:00'
    });
    vi.mocked(getGermCounts).mockResolvedValueOnce({
      updateTimestamp: '2026-01-01T00:00:00',
      slots: [{ slotIndex: 1, countDt: '2024-10-30', dayNoOfTest: -1, rep1NoSeedsGerm: 5 }]
    } as never);
    renderView();
    await screen.findByText(/Germination test result/i);

    expect(await screen.findByText('Count dates on or before day 0')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Calc' }));
    await waitFor(() => expect(calcMock).toHaveBeenCalledWith('123'));
  });

  it('shows day numbers from dayZero, not ones stored under an older rule (#2756)', async () => {
    vi.mocked(getGermCounts).mockResolvedValueOnce({
      updateTimestamp: '2026-01-01T00:00:00',
      slots: [{ slotIndex: 1, countDt: '2024-11-07', dayNoOfTest: 9 }]
    } as unknown as Awaited<ReturnType<typeof getGermCounts>>);
    renderView();

    await waitFor(() => expect(screen.getByTestId('germ-day-1')).toHaveTextContent('7'));
    expect(putMock).not.toHaveBeenCalled();
  });

  it('shows the derived Reps out of tolerance (#2915)', async () => {
    vi.mocked(getGerminationTestHeader).mockResolvedValueOnce(
      headerWith({ repsOutOfTolerance: '#1,#3' })
    );
    renderView();
    expect(await screen.findByLabelText('Reps out of tolerance')).toHaveValue('#1,#3');
  });

  it('Complete test within tolerance completes straight away (#2915)', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);

    fireEvent.click(screen.getByRole('button', { name: 'Complete test' }));
    await waitFor(() => expect(patchMock).toHaveBeenCalledWith(
      '123',
      expect.objectContaining({ testCompleteInd: true })
    ));
  });

  it('locks edits while completion is in flight and unlocks after failure', async () => {
    let rejectComplete: ((reason: Error) => void) | undefined;
    patchMock.mockImplementationOnce((_riaKey: string, _payload: Record<string, unknown>) => (
      new Promise((resolve, reject) => {
        rejectComplete = reject;
      })
    ));
    renderView();
    await screen.findByText(/Germination test result/i);

    fireEvent.click(screen.getByRole('button', { name: 'Complete test' }));

    await waitFor(() => expect(patchMock).toHaveBeenCalledTimes(1));
    expect(screen.getByLabelText('Begin date')).toBeDisabled();
    expect(screen.getByTestId('germ-date-trigger-1')).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Complete test' })).toBeDisabled();

    rejectComplete?.(new Error('completion failed'));
    await waitFor(() => expect(screen.getByLabelText('Begin date')).toBeEnabled());
  });

  it('flushes a pending date edit before completing', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);

    fireEvent.change(screen.getByLabelText('Begin date'), { target: { value: '2024/10/30' } });
    fireEvent.click(screen.getByRole('button', { name: 'Complete test' }));

    await waitFor(() => expect(patchMock).toHaveBeenCalledWith(
      '123',
      expect.objectContaining({
        actualBeginDateTime: '2024-10-30T00:00:00'
      })
    ));
    await waitFor(() => expect(patchMock).toHaveBeenCalledWith(
      '123',
      expect.objectContaining({ testCompleteInd: true })
    ));
  });

  it('Complete test out of tolerance asks first, and Cancel leaves it open (#2915)', async () => {
    // Rendered within tolerance; the reread Complete does finds Rep 1 out.
    vi.mocked(getGerminationTestHeader)
      .mockResolvedValueOnce(headerWith({}))
      .mockResolvedValueOnce(headerWith({ repsOutOfTolerance: '#1' }))
      .mockResolvedValueOnce(headerWith({ repsOutOfTolerance: '#1' }));
    renderView();
    await screen.findByText(/Germination test result/i);

    fireEvent.click(screen.getByRole('button', { name: 'Complete test' }));
    expect(await screen.findByText(/Replicate\(s\) #1 are out of tolerance/)).toBeInTheDocument();
    expect(screen.getByLabelText('Begin date')).toBeDisabled();
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(patchMock).not.toHaveBeenCalled();
    await waitFor(() => expect(screen.getByLabelText('Begin date')).toBeEnabled());

    fireEvent.click(screen.getByRole('button', { name: 'Complete test' }));
    await waitFor(() => expect(vi.mocked(getGerminationTestHeader)).toHaveBeenCalledTimes(3));
    fireEvent.click(await screen.findByRole('button', { name: 'Complete anyway' }));
    await waitFor(() => expect(patchMock).toHaveBeenCalledWith(
      '123',
      expect.objectContaining({ testCompleteInd: true })
    ));
  });

  it('a completed test cannot be completed again (#2915)', async () => {
    vi.mocked(getGerminationTestHeader).mockResolvedValueOnce(
      headerWith({ testCompleteInd: -1, acceptResultInd: 0 })
    );
    renderView();
    await screen.findByText(/Germination test result/i);
    expect(screen.getByRole('button', { name: 'Complete test' })).toBeDisabled();
  });

  it('an accepted test locks Calc and replicate Accept (#2756)', async () => {
    vi.mocked(getGerminationTestHeader).mockResolvedValueOnce(
      headerWith({ testCompleteInd: -1, acceptResultInd: -1 })
    );
    renderView();
    await screen.findByText(/Germination test result/i);

    expect(await screen.findByTestId('germ-acc-2')).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Calc' })).toBeDisabled();
  });

  it('does not offer Dryback on a non-G64 test (#2795)', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);
    expect(screen.queryByRole('button', { name: 'Dryback' })).not.toBeInTheDocument();
  });

  it('opens the Dryback modal on a G64 test (#2795)', async () => {
    vi.mocked(getGerminationTestHeader).mockResolvedValueOnce({
      ...headerWith({ testCompleteInd: 0, acceptResultInd: 0 }), activityTypeCd: 'G64'
    });
    renderView();
    await screen.findByText(/Germination test result/i);

    fireEvent.click(screen.getByRole('button', { name: 'Dryback' }));
    expect(await screen.findByText('G64 Dryback Calculation')).toBeInTheDocument();
  });

  it('shows the tray-derived dates read-only and saves an edited begin date via PATCH', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);
    expect(screen.getByLabelText('Into germinator')).toHaveValue('2024/10/31');
    expect(screen.getByLabelText('Into germinator')).toHaveAttribute('readonly');

    fireEvent.change(screen.getByLabelText('Begin date'), { target: { value: '2024/10/30' } });

    await waitFor(() => expect(patchMock).toHaveBeenCalledTimes(1), { timeout: 5000 });
    expect(patchMock.mock.calls[0][0]).toBe('123');
    expect(patchMock.mock.calls[0][1]).toMatchObject({
      testCategoryCode: 'QA',
      acceptResultInd: false,
      testCompleteInd: false,
      actualBeginDateTime: '2024-10-30T00:00:00'
    });
  });

  it('fills the count day numbers once a begin-date save returns a dayZero (#2756)', async () => {
    vi.mocked(getGerminationTestHeader).mockResolvedValueOnce({
      riaSkey: 123, activityTypeCd: 'G10', testCategoryCd: 'STD', testCompleteInd: 0, acceptResultInd: 0
    });
    vi.mocked(getGermCounts).mockResolvedValueOnce({
      updateTimestamp: '2026-01-01T00:00:00',
      slots: [{ slotIndex: 1, countDt: '2024-11-07' }]
    } as unknown as Awaited<ReturnType<typeof getGermCounts>>);
    patchMock.mockResolvedValueOnce({
      riaSkey: 123, activityTypeCd: 'G10', testCategoryCd: 'STD', dayZero: '2024-10-31'
    });
    renderView();
    await screen.findByText(/Germination test result/i);
    expect(await screen.findByTestId('germ-day-1')).toHaveTextContent('');

    fireEvent.change(screen.getByLabelText('Begin date'), { target: { value: '2024/10/30' } });

    await waitFor(() => expect(patchMock).toHaveBeenCalledTimes(1), { timeout: 5000 });
    await waitFor(() => expect(screen.getByTestId('germ-day-1')).toHaveTextContent('7'));
  });

  it('Calc saves a pending date edit before calculating (PR #2890 review)', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);
    fireEvent.change(screen.getByLabelText('Begin date'), { target: { value: '2024/10/30' } });

    fireEvent.click(screen.getByRole('button', { name: 'Calc' }));

    await waitFor(() => expect(calcMock).toHaveBeenCalledTimes(1));
    expect(patchMock).toHaveBeenCalledTimes(1);
    expect(patchMock.mock.invocationCallOrder[0]).toBeLessThan(calcMock.mock.invocationCallOrder[0]);
  });

  it('lays the activity dates out as one row, withdrawal before begin (#2945)', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);
    const table = document.querySelector('.germ-activity-table') as HTMLTableElement;
    const headers = Array.from(table.querySelectorAll('thead th')).map((th) => th.textContent);
    expect(headers.slice(0, 2)).toEqual(['Withdrawal date', 'Begin date']);
    expect(headers).not.toContain('Activities');
    expect(table.querySelectorAll('tbody tr')).toHaveLength(1);
  });

  it('does not save an invalid date, and shows why', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);
    fireEvent.change(screen.getByLabelText('Withdrawal date'), { target: { value: '2999/01/01' } });

    expect(await screen.findByText('Withdrawal date cannot be in the future')).toBeInTheDocument();
    await new Promise((resolve) => { setTimeout(resolve, 1200); });
    expect(patchMock).not.toHaveBeenCalled();
  });

  it('renders title and header card from the header API', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);
    expect(await screen.findByText('TST20170140')).toBeInTheDocument();
    expect(screen.getByText('07080')).toBeInTheDocument();
  });

  it('opens test history filtered to the current lot and activity type', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);

    fireEvent.click(screen.getByRole('button', { name: /test history/i }));

    expect(await screen.findByText('Seedlot 07080: Test history')).toBeInTheDocument();
    await waitFor(() => {
      expect(searchTestingActivities).toHaveBeenCalledWith(
        { lotNumbers: ['07080'], testTypes: ['G10'] },
        'actualEndDtTm',
        'asc',
        false,
        10,
        0
      );
    });
  });

  it('uses the family lot number for family-lot test history', async () => {
    vi.mocked(getGerminationTestHeader).mockResolvedValueOnce({
      riaSkey: 123,
      activityTypeCd: 'G10',
      testCategoryCd: 'QA',
      testCompleteInd: 0,
      acceptResultInd: 0,
      germinatorEntry: '2024-10-31',
      dayZero: '2024-10-31',
      requestId: 'TST20170140',
      seedlotNumber: '00000',
      familyLotNumber: 'F123456',
      vegetationState: 'SX'
    });
    renderView();
    await screen.findByText(/Germination test result/i);

    fireEvent.click(screen.getByRole('button', { name: /test history/i }));

    expect(await screen.findByText('Familylot F123456: Test history')).toBeInTheDocument();
    await waitFor(() => {
      expect(searchTestingActivities).toHaveBeenLastCalledWith(
        { lotNumbers: ['F123456'], testTypes: ['G10'] },
        'actualEndDtTm',
        'asc',
        false,
        10,
        0
      );
    });
  });

  it('defaults # seeds to 50 for QA category (AC4)', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);
    await waitFor(() => {
      expect(screen.getByTestId('germ-seeds-1')).toHaveValue('50');
    });
  });

  it('autosaves via PUT once a count date and count exist', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);
    setCountDate(1, '2024-11-04');
    fireEvent.change(screen.getByTestId('germ-count-1-1'), { target: { value: '5' } });
    await waitFor(() => expect(putMock).toHaveBeenCalled(), { timeout: 5000 });
    const payload = putMock.mock.calls[0][1];
    expect(payload.days[0]).toMatchObject({ slotIndex: 1, countDt: '2024-11-04', dayNoOfTest: 4 });
    expect(payload.replicates).toHaveLength(4);
  });

  // Extended timeout: this test includes a real 4s wait (on top of the
  // findByText/waitFor calls above it) to prove no autosave PUT fires while
  // blocked, which exceeds vitest's default 5000ms per-test timeout.
  //
  // Deviation from brief: the brief's first count value was '60'. The
  // shared header mock above sets testCategoryCd: 'QA', which per AC4 (and
  // Task 4's getDefaultSeeds) defaults totalNoSeeds to 50 for every
  // replicate. 60 already exceeds 50, so checkOverLimit flags it and blocks
  // the very first autosave -- the putMock.toHaveBeenCalled() wait below
  // would never resolve. Using '5' (consistent with the sibling autosave
  // test) keeps rep-1 within the 50-seed QA limit so the first save can
  // succeed, while '999' still clearly exceeds the limit for the block
  // assertion that follows.
  // C3: clearing a rep's "# seeds" must surface a validation error (so the
  // row is flagged) and block autosave, because the payload would otherwise
  // miss totalNoSeeds and the backend @NotNull would 400 the whole request.
  it('shows an error and blocks autosave when # seeds is cleared', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);
    setCountDate(1, '2024-11-04');
    fireEvent.change(screen.getByTestId('germ-count-1-1'), { target: { value: '5' } });
    await waitFor(() => expect(putMock).toHaveBeenCalled(), { timeout: 5000 });
    putMock.mockClear();
    // Clear rep 1's number of seeds.
    fireEvent.change(screen.getByTestId('germ-seeds-1'), { target: { value: '' } });
    expect(await screen.findByText('Number of seeds is required')).toBeInTheDocument();
    await new Promise((resolve) => { setTimeout(resolve, 4000); });
    expect(putMock).not.toHaveBeenCalled();
  }, 15000);

  it('blocks autosave while a rep is over limit (AC3)', async () => {
    renderView();
    await screen.findByText(/Germination test result/i);
    setCountDate(1, '2024-11-04');
    fireEvent.change(screen.getByTestId('germ-count-1-1'), { target: { value: '5' } });
    await waitFor(() => expect(putMock).toHaveBeenCalled(), { timeout: 5000 });
    putMock.mockClear();
    fireEvent.change(screen.getByTestId('germ-count-1-1'), { target: { value: '999' } });
    expect(await screen.findByText(/exceeds number of seeds/i)).toBeInTheDocument();
    await new Promise((resolve) => { setTimeout(resolve, 4000); });
    expect(putMock).not.toHaveBeenCalled();
  }, 15000);
});
