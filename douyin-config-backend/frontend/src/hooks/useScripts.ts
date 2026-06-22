/**
 * 话术模板管理 Hook
 */
import { useState, useEffect } from 'react';
import { message } from 'antd';
import { scriptsApi } from '@/api/scripts';
import type { Script, ScriptCreate, ScriptUpdate } from '@/types/script';

export const useScripts = (category?: string) => {
  const [data, setData] = useState<Script[]>([]);
  const [loading, setLoading] = useState(false);

  const fetchData = async (params?: { category?: string; enabled?: boolean }) => {
    setLoading(true);
    try {
      const response = await scriptsApi.list(params);
      setData(response.items);
    } catch (error) {
      message.error('获取数据失败');
    } finally {
      setLoading(false);
    }
  };

  const createScript = async (data: ScriptCreate) => {
    try {
      await scriptsApi.create(data);
      message.success('创建成功');
      fetchData(category ? { category } : undefined);
      return true;
    } catch (error) {
      return false;
    }
  };

  const updateScript = async (id: number, data: ScriptUpdate) => {
    try {
      await scriptsApi.update(id, data);
      message.success('更新成功');
      fetchData(category ? { category } : undefined);
      return true;
    } catch (error) {
      return false;
    }
  };

  const deleteScript = async (id: number) => {
    try {
      await scriptsApi.delete(id);
      message.success('删除成功');
      fetchData(category ? { category } : undefined);
      return true;
    } catch (error) {
      return false;
    }
  };

  useEffect(() => {
    fetchData(category ? { category } : undefined);
  }, [category]);

  return {
    data,
    loading,
    refresh: fetchData,
    createScript,
    updateScript,
    deleteScript,
  };
};
