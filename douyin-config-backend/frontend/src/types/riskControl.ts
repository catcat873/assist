/**
 * 风控配置类型定义
 */

export interface RiskControl {
  id: number;
  device_id: string | null;
  max_comments_per_day: number;
  max_dm_per_day: number;
  comment_interval_min: number;
  comment_interval_max: number;
  dm_interval_min: number;
  dm_interval_max: number;
  click_offset_range: number;
  delay_range_min: number;
  delay_range_max: number;
  created_at: string;
  updated_at: string;
}

export interface RiskControlUpdate {
  device_id?: string | null;
  max_comments_per_day?: number;
  max_dm_per_day?: number;
  comment_interval_min?: number;
  comment_interval_max?: number;
  dm_interval_min?: number;
  dm_interval_max?: number;
  click_offset_range?: number;
  delay_range_min?: number;
  delay_range_max?: number;
}
