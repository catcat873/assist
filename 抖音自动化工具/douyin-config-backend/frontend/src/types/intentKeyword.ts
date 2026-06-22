/**
 * 意向关键词类型定义
 */

export interface IntentKeyword {
  id: number;
  keyword: string;
  score: number;
  category: 'high' | 'medium' | 'low';
  enabled: boolean;
  match_count: number;
  created_at: string;
  updated_at: string;
}

export interface IntentKeywordCreate {
  keyword: string;
  score: number;
  category: string;
  enabled?: boolean;
}

export interface IntentKeywordUpdate {
  keyword?: string;
  score?: number;
  category?: string;
  enabled?: boolean;
}

export const INTENT_CATEGORIES = {
  high: '强意向',
  medium: '中意向',
  low: '弱意向',
} as const;
