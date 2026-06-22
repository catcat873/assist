/**
 * 激活码管理类型定义
 */

import type { PaginatedResponse } from '@/types/api';

export interface LicenseCodeItem {
  id: number;
  code: string;
  plan: string;
  duration_days: number;
  is_active: boolean;
  bound_device_id: string | null;
  activated_at: string | null;
  expires_at: string | null;
  created_at: string | null;
  updated_at: string | null;
  status: 'unused' | 'active' | 'expired' | 'disabled';
  remaining_days: number;
}

export type LicenseCodeListResponse = PaginatedResponse<LicenseCodeItem>;

export interface GenerateLicenseRequest {
  count: number;
  duration_days: number;
  plan: string;
}

export interface GenerateLicenseResponse {
  count: number;
  items: LicenseCodeItem[];
}

