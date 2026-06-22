/**
 * 意向关键词管理 Hook
 */
import { useState, useEffect } from 'react';
import { message } from 'antd';
import { intentKeywordsApi } from '@/api/intentKeywords';
import type { IntentKeyword, IntentKeywordCreate, IntentKeywordUpdate } from '@/types/intentKeyword';

export const useIntentKeywords = () => {
  const [data, setData] = useState<IntentKeyword[]>([]);
  const [loading, setLoading] = useState(false);

  const fetchData = async (params?: { category?: string; enabled?: boolean }) => {
    setLoading(true);
    try {
      const response = await intentKeywordsApi.list(params);
      setData(response.items);
    } catch (error) {
      message.error('获取数据失败');
    } finally {
      setLoading(false);
    }
  };

  const createKeyword = async (data: IntentKeywordCreate) => {
    try {
      await intentKeywordsApi.create(data);
      message.success('创建成功');
      fetchData();
      return true;
    } catch (error) {
      return false;
    }
  };

  const updateKeyword = async (id: number, data: IntentKeywordUpdate) => {
    try {
      await intentKeywordsApi.update(id, data);
      message.success('更新成功');
      fetchData();
      return true;
    } catch (error) {
      return false;
    }
  };

  const deleteKeyword = async (id: number) => {
    try {
      await intentKeywordsApi.delete(id);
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
    refresh: fetchData,
    createKeyword,
    updateKeyword,
    deleteKeyword,
  };
};
