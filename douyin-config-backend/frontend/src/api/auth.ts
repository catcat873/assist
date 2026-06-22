import client from './client';

export interface UserInfo {
  id: number;
  username: string;
  activation_code: string;
  is_active: boolean;
  created_at: string;
}

export interface AuthResult {
  access_token: string;
  token_type: string;
  user: UserInfo;
}

const isLicensePortal = import.meta.env.VITE_LICENSE_PORTAL === 'true';

export const authApi = {
  /** 注册：激活码管理端注册的账号自动设为管理员 */
  register: (username: string, password: string) =>
    client.post<AuthResult>('/auth/register', {
      username,
      password,
      is_admin: isLicensePortal,
    }),

  /** 登录：3333 管理端走 /auth/admin-login，3000 普通端走 /auth/login */
  login: (username: string, password: string) =>
    client.post<AuthResult>(
      isLicensePortal ? '/auth/admin-login' : '/auth/login',
      { username, password },
    ),

  me: () => client.get<UserInfo>('/auth/me'),
};

// ---------- 本地存储工具 ----------

const TOKEN_KEY = 'dy_token';
const USER_KEY = 'dy_user';

export const authStorage = {
  saveAuth(result: AuthResult) {
    localStorage.setItem(TOKEN_KEY, result.access_token);
    localStorage.setItem(USER_KEY, JSON.stringify(result.user));
  },
  getToken(): string | null {
    return localStorage.getItem(TOKEN_KEY);
  },
  getUser(): UserInfo | null {
    const raw = localStorage.getItem(USER_KEY);
    return raw ? (JSON.parse(raw) as UserInfo) : null;
  },
  clear() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  },
  isLoggedIn(): boolean {
    return !!localStorage.getItem(TOKEN_KEY);
  },
};
