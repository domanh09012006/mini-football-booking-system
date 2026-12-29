import axios from 'axios';
import type { PriceRuleConflictDetail, ProblemDetailError } from '../types/api';

export const AUTH_TOKEN_KEY = 'sanbong_jwt_token';
export const AUTH_USER_KEY = 'sanbong_auth_user';

export interface ParsedApiError {
  status?: number;
  message: string;
  fieldErrors: Record<string, string>;
  conflict?: PriceRuleConflictDetail;
  venuePhone?: string;
  isNetworkError: boolean;
}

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
        window.dispatchEvent(
          new CustomEvent('sanbong:unauthorized', {
            detail: { isMeCheck: url.includes('/auth/me') },
          }),
        );
      }
    }
    return Promise.reject(error);
  },
);

export function parseApiError(
  error: unknown,
  fallback = 'Không thể kết nối đến máy chủ, vui lòng thử lại sau.',
): ParsedApiError {
  if (axios.isAxiosError(error)) {
    const status = error.response?.status;
    if (!error.response) {
      return {
        message: 'Không thể kết nối đến máy chủ. Vui lòng kiểm tra kết nối mạng và thử lại.',
        fieldErrors: {},
        isNetworkError: true,
      };
    }

    const data = error.response.data as ProblemDetailError | undefined;
    const fieldErrors: Record<string, string> = data?.errors ? { ...data.errors } : {};

    if (status === 401) {
      return {
        status,
        message: data?.detail || 'Email hoặc mật khẩu không đúng',
        fieldErrors,
        isNetworkError: false,
      };
    }

    if (status === 409) {
      return {
        status,
        message: data?.detail || 'Dữ liệu bị trùng hoặc xung đột trong hệ thống',
        fieldErrors,
        conflict: data?.conflict,
        venuePhone: data?.venuePhone,
        isNetworkError: false,
      };
    }

    if (status === 400) {
      const firstFieldErr = Object.values(fieldErrors)[0];
      return {
        status,
        message: data?.detail || firstFieldErr || 'Vui lòng kiểm tra lại thông tin đã nhập',
        fieldErrors,
        isNetworkError: false,
      };
    }

    if (status && status >= 500) {
      return {
        status,
        message: 'Hệ thống đang gặp sự cố tạm thời. Vui lòng thử lại sau.',
        fieldErrors: {},
        isNetworkError: false,
      };
    }

    return {
      status,
      message: data?.detail || data?.title || fallback,
      fieldErrors,
      isNetworkError: false,
    };
  }

  if (error instanceof Error && error.message) {
    return {
      message: error.message,
      fieldErrors: {},
      isNetworkError: false,
    };
  }

  return {
    message: fallback,
    fieldErrors: {},
    isNetworkError: false,
  };
}

export function extractApiErrorMessage(error: unknown, fallback = 'Không thể kết nối đến máy chủ'): string {
  const parsed = parseApiError(error, fallback);
  const firstField = Object.values(parsed.fieldErrors)[0];
  return firstField || parsed.message;
}
