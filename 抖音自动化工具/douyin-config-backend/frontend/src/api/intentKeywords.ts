/**
 * 意向关键词 API
 */
import client from './client';
import type { IntentKeyword, IntentKeywordCreate, IntentKeywordUpdate } from '@/types/intentKeyword';

export const intentKeywordsApi = {
  /**
   * 获取意向关键词列表
   */
  list: (params?: { category?: string; enabled?: boolean }) => {
    return client.get<{ items: IntentKeyword[] }>('/keywords/intent', { params });
  },

  /**
   * 创建意向关键词
   */
  create: (data: IntentKeywordCreate) => {
    return client.post<IntentKeyword>('/keywords/intent', data);
  },

  /**
   * 更新意向关键词
   */
  update: (id: number, data: IntentKeywordUpdate) => {
    return client.put<IntentKeyword>(`/keywords/intent/${id}`, data);
  },

  /**
   * 删除意向关键词
   */
  delete: (id: number) => {
    return client.delete<null>(`/keywords/intent/${id}`);
  },
};
