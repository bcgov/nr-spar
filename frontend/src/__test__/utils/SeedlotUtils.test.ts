import { describe, expect, it } from 'vitest';

import { searchResultToDisplayObj } from '../../utils/SeedlotUtils';
import MultiOptionsObj from '../../types/MultiOptionsObject';
import { SeedlotSearchResultType } from '../../types/SeedlotType';

const vegCodes: MultiOptionsObj[] = [
  { code: 'FDI', description: 'Interior Douglas-fir', label: 'FDI - Interior Douglas-fir' }
];

const row: SeedlotSearchResultType = {
  seedlotNumber: '63001',
  statusCode: 'SUB',
  statusDescription: 'Submitted',
  geneticClassCode: 'A',
  species: 'FDI',
  applicantClientNumber: '00012797',
  applicantLocationCode: '01',
  intendedForCrownLand: true,
  collectionStartDate: '2026-03-01',
  declaredUserId: 'IDIR\\JDOE',
  // Noon UTC, so the Vancouver date is the same day.
  declaredAt: '2026-05-02T12:00:00',
  approvedAt: null,
  createdAt: '2026-01-01T12:00:00',
  updatedAt: '2026-05-03T12:00:00'
};

describe('searchResultToDisplayObj', () => {
  it('maps a search row to what the seedlot table shows', () => {
    expect(searchResultToDisplayObj(row, vegCodes)).toEqual({
      seedlotNumber: '63001',
      seedlotClass: 'A-class',
      seedlotSpecies: 'FDI - Interior Douglas-fir',
      seedlotStatus: 'Submitted',
      entryUserId: 'IDIR\\JDOE',
      entryTimestamp: 'May 02, 2026',
      applicantAgency: '00012797',
      locationCode: '01',
      createdAt: 'Jan 01, 2026',
      lastUpdatedAt: 'May 03, 2026',
      approvedAt: '--'
    });
  });

  it('uses placeholders for missing values and the code for unknown species', () => {
    const display = searchResultToDisplayObj(
      {
        ...row, geneticClassCode: null, declaredUserId: null, declaredAt: null, species: 'ZZZ'
      },
      vegCodes
    );
    expect(display.seedlotClass).toBe('--');
    expect(display.entryUserId).toBe('--');
    expect(display.entryTimestamp).toBe('--');
    expect(display.seedlotSpecies).toBe('ZZZ');
  });
});
