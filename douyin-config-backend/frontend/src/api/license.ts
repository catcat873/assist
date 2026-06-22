/**
 * 激活码管理 API
 */
import { client } from '@/api/client';
import type {
  GenerateLicenseRequest,
  GenerateLicenseResponse,
  LicenseCodeListResponse,
} from '@/types/license';

export const licenseApi = {
  list(params: { page?: number; size?: number } = {}) {
    const { page = 1, size = 20 } = params;
    return client.get<LicenseCodeListResponse>(`/license/codes?page=${page}&size=${size}`);
  },

  generate(payload: GenerateLicenseRequest) {
    const query = new URLSearchParams({
      count: String(payload.count),
      duration_days: String(payload.duration_days),
      plan: payload.plan,
    }).toString();
    return client.post<GenerateLicenseResponse>(`/license/codes/generate?${query}`);
  },

  disable(code: string) {
    return client.post(`/license/codes/${encodeURIComponent(code)}/disable`);
  },

  enable(code: string) {
    return client.post(`/license/codes/${encodeURIComponent(code)}/enable`);
  },
};

