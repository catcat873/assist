/**
 * 搜索关键词类型定义
 */

export interface Keyword {
  id: number;
  keyword: string;
  priority: number;
  enabled: boolean;
  usage_count: number;
  remark?: string;
  created_at: string;
  updated_at: string;
}

export interface KeywordCreate {
  keyword: string;
  priority?: number;
  enabled?: boolean;
  remark?: string;
}

export interface KeywordUpdate {
  keyword?: string;
  priority?: number;
  enabled?: boolean;
  remark?: string;
}
