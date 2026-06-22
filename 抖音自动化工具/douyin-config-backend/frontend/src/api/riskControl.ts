/**
 * 风控配置 API
 */
import client from './client';
import type { RiskControl, RiskControlUpdate } from '@/types/riskControl';

export const riskControlApi = {
  /**
   * 获取风控配置
   */
  get: (device_id?: string) => {
    return client.get<RiskControl>('/risk-control', {
      params: device_id ? { device_id } : undefined,
    });
  },

  /**
   * 更新风控配置
   */
  update: (data: RiskControlUpdate) => {
    return client.put<RiskControl>('/risk-control', data);
  },
};
