/**
 * 关键词管理 Hook
 */
import { useState, useEffect } from 'react';
import { message } from 'antd';
import { keywordsApi } from '@/api/keywords';
import type { Keyword, KeywordCreate, KeywordUpdate } from '@/types/keyword';

export const useKeywords = () => {
  const [data, setData] = useState<Keyword[]>([]);
  const [loading, setLoading] = useState(false);
  const [total, setTotal] = useState(0);

  const fetchData = async (params?: { enabled?: boolean; page?: number; size?: number }) => {
    setLoading(true);
    try {
      const response = await keywordsApi.list(params);
      setData(response.items);
      setTotal(response.total);
    } catch (error) {
      message.error('获取数据失败');
    } finally {
      setLoading(false);
    }
  };

  const createKeyword = async (data: KeywordCreate) => {
    try {
      await keywordsApi.create(data);
      message.success('创建成功');
      fetchData();
      return true;
    } catch (error) {
      return false;
    }
  };

  const updateKeyword = async (id: number, data: KeywordUpdate) => {
    try {
      await keywordsApi.update(id, data);
      message.success('更新成功');
      fetchData();
      return true;
    } catch (error) {
      return false;
    }
  };

  const deleteKeyword = async (id: number) => {
    try {
      await keywordsApi.delete(id);
      message.success('删除成功');
      fetchData();
      return true;
    } catch (error) {
      return false;
    }
  };

  useEffect(() => {
    fetchData();
  }, []);

  return {
    data,
    loading,
    total,
    refresh: fetchData,
    createKeyword,
    updateKeyword,
    deleteKeyword,
  };
};
