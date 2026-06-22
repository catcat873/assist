/**
 * 微信配置 API
 */
import client from './client';
import type { WechatConfig, WechatConfigUpdate } from '@/types/wechat';

export const wechatApi = {
  /**
   * 获取微信配置
   */
  get: () => {
    return client.get<WechatConfig>('/wechat');
  },

  /**
   * 更新微信配置
   */
  update: (data: WechatConfigUpdate) => {
    return client.put<WechatConfig>('/wechat', data);
  },
};
