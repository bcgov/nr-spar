import { describe, it, expect } from 'vitest';
import isEditConflict from '../../../views/CONSEP/TestingActivities/hooks/isEditConflict';

describe('isEditConflict', () => {
  it.each([
    { response: { status: 409, data: { code: 'EDIT_CONFLICT' } } },
    { response: { status: 409 } },
    { response: { status: 409, data: { message: 'Please reselect.' } } }
  ])('recognizes structured and legacy conflicts', (error) => {
    expect(isEditConflict(error)).toBe(true);
  });

  it.each([
    { response: { status: 409, data: { code: 'OTHER_CONFLICT' } } },
    { response: { status: 400, data: { code: 'EDIT_CONFLICT' } } },
    new Error('Network error'),
    null
  ])('does not classify other errors as edit conflicts', (error) => {
    expect(isEditConflict(error)).toBe(false);
  });
});
