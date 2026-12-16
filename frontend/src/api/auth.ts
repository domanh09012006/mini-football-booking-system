import { apiClient } from './client';
import type { AuthResponse, UserSummary } from '../types/api';

export interface LoginPayload {
  email: string;
  password: string;
}

export interface RegisterPayload {
  email: string;
  password: string;
  phone: string;
}

export async function loginApi(payload: LoginPayload): Promise<AuthResponse> {
  const { data } = await apiClient.post<AuthResponse>('/auth/login', payload);
  return data;
}

export async function registerApi(payload: RegisterPayload): Promise<AuthResponse> {
  const { data } = await apiClient.post<AuthResponse>('/auth/register', payload);
  return data;
}

export async function getMeApi(): Promise<UserSummary> {
  const { data } = await apiClient.get<UserSummary>('/auth/me');
  return {
    ...data,
    phone: data.phone ?? null,
  };
}
