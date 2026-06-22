/**
 * 搜索关键词 API
 */
import client from './client';
import type { PaginatedResponse } from '@/types/api';
import type { Keyword, KeywordCreate, KeywordUpdate } from '@/types/keyword';

export const keywordsApi = {
  /**
   * 获取关键词列表
   */
  list: (params?: { enabled?: boolean; page?: number; size?: number }) => {
    return client.get<PaginatedResponse<Keyword>>('/keywords/search', { params });
  },

  /**
   * 创建关键词
   */
  create: (data: KeywordCreate) => {
    return client.post<Keyword>('/keywords/search', data);
  },

  /**
   * 更新关键词
   */
  update: (id: number, data: KeywordUpdate) => {
    return client.put<Keyword>(`/keywords/search/${id}`, data);
  },

  /**
   * 删除关键词
   */
  delete: (id: number) => {
    return client.delete<null>(`/keywords/search/${id}`);
  },
};
