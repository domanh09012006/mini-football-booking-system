import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { getMeApi, loginApi, registerApi, type LoginPayload, type RegisterPayload } from '../api/auth';
import { AUTH_TOKEN_KEY, AUTH_USER_KEY } from '../api/client';
import type { AuthResponse, UserSummary } from '../types/api';

interface AuthContextValue {
  token: string | null;
  user: UserSummary | null;
  isAuthenticated: boolean;
  isInitializing: boolean;
  sessionExpiredMessage: string | null;
  clearSessionExpiredMessage: () => void;
  login: (payload: LoginPayload) => Promise<AuthResponse>;
  register: (payload: RegisterPayload) => Promise<AuthResponse>;
  setSession: (auth: AuthResponse) => void;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

function normalizeUser(user: UserSummary): UserSummary {
  return {
    id: user.id,
    email: user.email,
    role: user.role,
    phone: user.phone ?? null,
  };
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [token, setToken] = useState<string | null>(() => localStorage.getItem(AUTH_TOKEN_KEY));
  const [user, setUser] = useState<UserSummary | null>(null);
  const [isInitializing, setIsInitializing] = useState<boolean>(() => Boolean(localStorage.getItem(AUTH_TOKEN_KEY)));
  const [sessionExpiredMessage, setSessionExpiredMessage] = useState<string | null>(null);

  const clearSessionExpiredMessage = useCallback(() => {
    setSessionExpiredMessage(null);
  }, []);

  const logout = useCallback(() => {
    localStorage.removeItem(AUTH_TOKEN_KEY);
    localStorage.removeItem(AUTH_USER_KEY);
    setToken(null);
    setUser(null);
    queryClient.clear();
  }, [queryClient]);

  const setSession = useCallback((auth: AuthResponse) => {
    const safeUser = normalizeUser(auth.user);
    localStorage.setItem(AUTH_TOKEN_KEY, auth.accessToken);
    localStorage.setItem(AUTH_USER_KEY, JSON.stringify(safeUser));
    setToken(auth.accessToken);
    setUser(safeUser);
    setSessionExpiredMessage(null);
  }, []);

  const login = useCallback(
    async (payload: LoginPayload): Promise<AuthResponse> => {
      const result = await loginApi(payload);
      setSession(result);
      return result;
    },
    [setSession],
  );

  const register = useCallback(
    async (payload: RegisterPayload): Promise<AuthResponse> => {
      const result = await registerApi(payload);
      setSession(result);
      return result;
    },
    [setSession],
  );

  useEffect(() => {
    const storedToken = localStorage.getItem(AUTH_TOKEN_KEY);
    if (!storedToken) {
      setIsInitializing(false);
      return;
    }

    let cancelled = false;
    getMeApi()
      .then((me) => {
        if (cancelled) return;
        const safeUser = normalizeUser(me);
        localStorage.setItem(AUTH_USER_KEY, JSON.stringify(safeUser));
        setToken(storedToken);
        setUser(safeUser);
      })
      .catch(() => {
        if (cancelled) return;
        localStorage.removeItem(AUTH_TOKEN_KEY);
        localStorage.removeItem(AUTH_USER_KEY);
        setToken(null);
        setUser(null);
      })
      .finally(() => {
        if (!cancelled) {
          setIsInitializing(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    const handleUnauthorized = (event: Event) => {
      const customEvent = event as CustomEvent<{ isMeCheck?: boolean }>;
      logout();
      if (!customEvent.detail?.isMeCheck) {
        setSessionExpiredMessage('Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.');
      }
    };
    window.addEventListener('sanbong:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('sanbong:unauthorized', handleUnauthorized);
  }, [logout]);

  const value = useMemo<AuthContextValue>(
    () => ({
      token,
      user,
      isAuthenticated: Boolean(token && user),
      isInitializing,
      sessionExpiredMessage,
      clearSessionExpiredMessage,
      login,
      register,
      setSession,
      logout,
    }),
    [
      token,
      user,
      isInitializing,
      sessionExpiredMessage,
      clearSessionExpiredMessage,
      login,
      register,
      setSession,
      logout,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
