/**
 * 话术模板类型定义
 */

export interface Script {
  id: number;
  category: 'greeting' | 'introduce' | 'wechat' | 'guide';
  content: string;
  enabled: boolean;
  usage_count: number;
  remark?: string;
  created_at: string;
  updated_at: string;
}

export interface ScriptCreate {
  category: string;
  content: string;
  enabled?: boolean;
  remark?: string;
}

export interface ScriptUpdate {
  category?: string;
  content?: string;
  enabled?: boolean;
  remark?: string;
}

export const SCRIPT_CATEGORIES = {
  comment: '评论话术',
  greeting: '打招呼话术',
  introduce: '价值介绍话术',
  wechat: '微信引导话术',
  guide: '通用引导话术',
} as const;
