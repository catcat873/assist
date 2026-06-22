/**
 * 微信配置类型定义
 */

export interface WechatConfig {
  id: number;
  primary_wechat: string;
  backup_wechats: string[];
  auto_rotate: boolean;
  created_at: string;
  updated_at: string;
}

export interface WechatConfigUpdate {
  primary_wechat?: string;
  backup_wechats?: string[];
  auto_rotate?: boolean;
}
