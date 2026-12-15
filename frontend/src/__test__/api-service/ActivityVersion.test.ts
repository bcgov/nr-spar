import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AxiosHeaders } from 'axios';
import testingActivitiesAPI from '../../api-service/consep/testingActivitiesAPI';
import { deleteImpurity, patchImpurities } from '../../api-service/consep/impuritiesAPI';
import { readActivityVersion } from '../../api-service/consep/activityVersion';
import { deleteGerminatorTray, deleteTestFromTray } from '../../api-service/consep/germinatorTrayAPI';
import api from '../../api-service/api';

vi.mock('../../api-service/api', () => ({
  default: { delete: vi.fn(), patch: vi.fn(), post: vi.fn() }
}));

describe('CONSEP activity mutation versions', () => {
  beforeEach(() => {
    const response = {
      data: [], headers: {}, status: 200, statusText: 'OK', config: { headers: new AxiosHeaders() }
    };
    vi.mocked(api.delete).mockReset().mockResolvedValue(response);
    vi.mocked(api.patch).mockReset().mockResolvedValue(response);
    vi.mocked(api.post).mockReset().mockResolvedValue(response);
  });

  it('sends encoded timestamps and the empty legacy version on replicate deletes', async () => {
    await testingActivitiesAPI('moistureTest', 'deleteSingleReplicate', {
      riaKey: '12', replicateNumber: 3, version: '2025-01-01T10:20:30.123456'
    });
    expect(api.delete).toHaveBeenCalledWith(
      expect.stringContaining('/12/3?updateTimestamp=2025-01-01T10%3A20%3A30.123456')
    );

    await testingActivitiesAPI('purityTest', 'deleteMultipleReplicates', {
      riaKey: '12', replicateNumbers: [1, 2], version: null
    });
    expect(api.delete).toHaveBeenCalledWith(
      expect.stringContaining('/12/replicates?ids=1,2&updateTimestamp=')
    );
  });

  it('sends the activity version with debris edits', async () => {
    await patchImpurities('12', [], '2025-01-01T10:20:30.123456');
    await deleteImpurity('12', '1', '2', null);
    expect(api.patch).toHaveBeenCalledWith(
      expect.stringContaining('/debris/12?updateTimestamp=2025-01-01T10%3A20%3A30.123456'),
      []
    );
    expect(api.delete).toHaveBeenCalledWith(
      expect.stringContaining('/debris/12/1/2?updateTimestamp=')
    );
  });

  it('sends legacy null versions for tray detach and delete', async () => {
    await deleteTestFromTray(7, 12, null, 2);
    await deleteGerminatorTray(7, 2, [{ riaSkey: 12, updateTimestamp: null }]);
    expect(api.delete).toHaveBeenCalledWith(
      expect.stringContaining('/7/tests/12?activityUpdateTimestamp=&revisionCount=2')
    );
    expect(api.post).toHaveBeenCalledWith(
      expect.stringContaining('/7/delete?revisionCount=2'),
      [{ riaSkey: 12, updateTimestamp: null }]
    );
  });

  it('requires the version header instead of silently reusing a stale token', () => {
    expect(readActivityVersion({ headers: { 'x-activity-update-timestamp': '2025-01-01T10:20:30.123456' } }))
      .toBe('2025-01-01T10:20:30.123456');
    expect(() => readActivityVersion({ headers: {} })).toThrow(/Reload/);
  });
});
