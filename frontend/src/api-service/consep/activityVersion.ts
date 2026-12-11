import { AxiosResponse } from 'axios';

export type ActivityVersion = string | null;

export const activityVersionParameter = (version: ActivityVersion): string => (
  encodeURIComponent(version === null ? '' : version)
);

export const readActivityVersion = (response: Pick<AxiosResponse, 'headers'>): string => {
  const version = response.headers['x-activity-update-timestamp'];
  if (typeof version !== 'string' || version.length === 0) {
    throw new Error('The server did not return an activity version. Reload before editing again.');
  }
  return version;
};
