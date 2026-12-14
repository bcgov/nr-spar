/* eslint-disable no-undef */
import {
  toCspRequestSearchFilter,
  toCspRequestView
} from '../../api-service/consep/cspRequestSearchAPI';
import { defaultSearchParams } from '../../views/CONSEP/CspRequests/CspRequestSearch/constants';

const criteriaOf = (form: Parameters<typeof toCspRequestSearchFilter>[0]) => (
  toCspRequestSearchFilter(form).criteria ?? []
);

describe('toCspRequestSearchFilter', () => {
  it('filters only the default statuses when every request type is selected', () => {
    expect(criteriaOf(defaultSearchParams)).toEqual([
      { field: 'sprRqstStatusSt', operator: 'IN', values: ['PND', 'APP', 'ACT', 'COM'] }
    ]);
  });

  it('ignores every other criterion when a request ID is entered', () => {
    expect(criteriaOf({
      ...defaultSearchParams,
      requestId: 'csp20250001',
      seedlotNumber: '123',
      species: 'FDC'
    })).toEqual([
      { field: 'reqId', operator: 'EQ', values: ['CSP20250001'] }
    ]);
  });

  it('pads seedlot numbers to 5 digits', () => {
    expect(criteriaOf({ seedlotNumber: '123' })).toEqual([
      { field: 'seedlotSample', operator: 'EQ', values: ['00123'] }
    ]);
  });

  it('maps priority to whether a priority date exists', () => {
    expect(criteriaOf({ priority: 'priority' })).toEqual([
      { field: 'priorityDt', operator: 'IS_NOT_NULL' }
    ]);
    expect(criteriaOf({ priority: 'nonPriority' })).toEqual([
      { field: 'priorityDt', operator: 'IS_NULL' }
    ]);
  });

  it('matches the request agency against any owner of the seedlot', () => {
    expect(criteriaOf({
      requestAgencyClientNumber: '00012345',
      requestAgencyLocationCode: '01'
    })).toEqual([
      {
        field: 'seedlotOwners',
        operator: 'EXISTS',
        where: {
          logic: 'AND',
          criteria: [
            { field: 'clientNumber', operator: 'EQ', values: ['00012345'] },
            { field: 'clientLocnCode', operator: 'EQ', values: ['01'] }
          ]
        }
      }
    ]);
  });
});

describe('toCspRequestView', () => {
  it('uses actual dates unless planned is chosen', () => {
    expect(toCspRequestView({})).toBe('ACTUAL');
    expect(toCspRequestView({ dates: 'PLANNED' })).toBe('PLANNED');
  });

  it('uses the owner view, which only has actual dates, for one line per owner', () => {
    expect(toCspRequestView({ dates: 'PLANNED', perOwner: true })).toBe('OWNERS');
  });
});
