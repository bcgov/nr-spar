import { AxiosResponse } from 'axios';
import ApiConfig from '../ApiConfig';
import api from '../api';
import { ImpurityPayload, RichImpurityType } from '../../views/CONSEP/TestingActivities/PurityContent/definitions';
import { ActivityVersion, activityVersionParameter } from './activityVersion';

export const patchImpurities = (
  riaKey: string,
  payload: ImpurityPayload[],
  version: ActivityVersion
): Promise<AxiosResponse<RichImpurityType[]>> => {
  const url = `${ApiConfig.purityTest}/debris/${riaKey}?updateTimestamp=${activityVersionParameter(version)}`;
  return api.patch(url, payload);
};

export const deleteImpurity = (
  riaKey: string,
  replicateNumber: string,
  debrisRank: string,
  version: ActivityVersion
): Promise<AxiosResponse<RichImpurityType[]>> => {
  const url = `${ApiConfig.purityTest}/debris/${riaKey}/${replicateNumber}/${debrisRank}?updateTimestamp=${activityVersionParameter(version)}`;
  return api.delete(url);
};
