/**
 * 话术模板 API
 */
import client from './client';
import type { Script, ScriptCreate, ScriptUpdate } from '@/types/script';

export const scriptsApi = {
  /**
   * 获取话术列表
   */
  list: (params?: { category?: string; enabled?: boolean }) => {
    return client.get<{ items: Script[] }>('/scripts', { params });
  },

  /**
   * 创建话术
   */
  create: (data: ScriptCreate) => {
    return client.post<Script>('/scripts', data);
  },

  /**
   * 更新话术
   */
  update: (id: number, data: ScriptUpdate) => {
    return client.put<Script>(`/scripts/${id}`, data);
  },

  /**
   * 删除话术
   */
  delete: (id: number) => {
    return client.delete<null>(`/scripts/${id}`);
  },
};
