/**
 * Axios 客户端配置
 */
import axios, { AxiosInstance, AxiosRequestConfig, AxiosResponse } from 'axios';
import { message } from 'antd';
import type { ApiResponse } from '@/types/api';

interface CustomAxiosInstance extends AxiosInstance {
  get<T = any>(url: string, config?: AxiosRequestConfig): Promise<T>;
  post<T = any>(url: string, data?: any, config?: AxiosRequestConfig): Promise<T>;
  put<T = any>(url: string, data?: any, config?: AxiosRequestConfig): Promise<T>;
  delete<T = any>(url: string, config?: AxiosRequestConfig): Promise<T>;
}

const axiosInstance = axios.create({
  baseURL: '/api',
  timeout: 10000,
  headers: { 'Content-Type': 'application/json' },
});

// 请求拦截：自动附加 JWT
axiosInstance.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('dy_token');
    if (token) {
      config.headers = config.headers ?? {};
      config.headers['Authorization'] = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error),
);

// 响应拦截
axiosInstance.interceptors.response.use(
  (response: AxiosResponse<ApiResponse>): any => {
    const data = response.data;
    if (data.code !== 200) {
      message.error(data.message || '请求失败');
      return Promise.reject(new Error(data.message || '请求失败'));
    }
    return data.data;
  },
  (error) => {
    if (error.response) {
      const status = error.response.status;
      if (status === 401) {
        localStorage.removeItem('dy_token');
        localStorage.removeItem('dy_user');
        // 跳转到登录页（避免循环依赖，直接操作 location）
        if (!window.location.pathname.startsWith('/login')) {
          window.location.href = '/login';
        }
        return Promise.reject(error);
      }
      const msgMap: Record<number, string> = {
        400: '请求参数错误',
        403: '拒绝访问',
        404: '请求的资源不存在',
        500: '服务器错误',
      };
      message.error(msgMap[status] ?? '网络错误');
    } else if (error.request) {
      message.error('网络错误，请检查网络连接');
    } else {
      message.error('请求失败');
    }
    return Promise.reject(error);
  },
);

const client = axiosInstance as CustomAxiosInstance;
export { client };
export default client;
