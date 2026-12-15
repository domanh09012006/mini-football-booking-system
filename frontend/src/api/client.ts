import axios from 'axios';
import type { ProblemDetailError } from '../types/api';

export const AUTH_TOKEN_KEY = 'sanbong_jwt_token';
export const AUTH_USER_KEY = 'sanbong_auth_user';

export const apiClient = axios.create({
  baseURL: '/api',
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 15000,
});

apiClient.interceptors.request.use((config) => {
  const token = localStorage.getItem(AUTH_TOKEN_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      const url = error.config?.url ?? '';
      if (!url.includes('/auth/login') && !url.includes('/auth/register')) {
        localStorage.removeItem(AUTH_TOKEN_KEY);
        localStorage.removeItem(AUTH_USER_KEY);
        window.dispatchEvent(new CustomEvent('sanbong:unauthorized'));
      }
    }
    return Promise.reject(error);
  },
);

export function extractApiErrorMessage(error: unknown, fallback = 'Không thể kết nối đến máy chủ'): string {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as ProblemDetailError | undefined;
    if (data?.errors && Object.keys(data.errors).length > 0) {
      const firstError = Object.values(data.errors)[0];
      if (firstError) return firstError;
    }
    if (data?.detail) return data.detail;
    if (data?.title) return data.title;
    if (error.response?.status === 404) return 'Không tìm thấy dữ liệu yêu cầu';
    if (error.response?.status === 403) return 'Bạn không có quyền thực hiện thao tác này';
    if (error.response?.status === 401) return 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại';
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return fallback;
}
