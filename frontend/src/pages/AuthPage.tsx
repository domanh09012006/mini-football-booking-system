import { useEffect, useState } from 'react';
import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { parseApiError } from '../api/client';
import { LoadingSpinner } from '../components/LoadingSpinner';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { Tabs } from '../components/ui/Tabs';
import { useAuth } from '../hooks/useAuth';
import { useRetryCooldown } from '../hooks/useRetryCooldown';
import {
  loginSchema,
  registerSchema,
  type LoginFormValues,
  type RegisterFormValues,
} from '../schemas/auth';

type AuthMode = 'login' | 'register';

const AUTH_TABS: { value: AuthMode; label: string }[] = [
  { value: 'login', label: 'Đăng nhập' },
  { value: 'register', label: 'Đăng ký' },
];

function EyeIcon({ visible }: { visible: boolean }) {
  if (visible) {
    return (
      <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
        <path strokeLinecap="round" strokeLinejoin="round" d="M3 3l18 18" />
        <path
          strokeLinecap="round"
          strokeLinejoin="round"
          d="M10.58 10.58a2 2 0 102.83 2.83M9.88 5.09A10.94 10.94 0 0112 4.91c5 0 9.27 3.11 11 7.09a11.77 11.77 0 01-4.04 5.19M6.61 6.61A11.78 11.78 0 001 12c1.73 3.98 6 7.09 11 7.09a10.9 10.9 0 004.12-.81"
        />
      </svg>
    );
  }
  return (
    <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
      <path
        strokeLinecap="round"
        strokeLinejoin="round"
        d="M1 12s4-7 11-7 11 7 11 7-4 7-11 7S1 12 1 12z"
      />
      <circle cx="12" cy="12" r="3" />
    </svg>
  );
}

function SoccerPitchBadge() {
  return (
    <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-xl bg-turf-700 text-white shadow-sm">
      <svg className="h-7 w-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
        <circle cx="12" cy="12" r="9" />
        <path strokeLinecap="round" strokeLinejoin="round" d="M12 7.5l3.5 2.5-1.3 4.2H9.8L8.5 10 12 7.5z" />
        <path strokeLinecap="round" d="M12 3v4.5M20.5 9l-5 1M17.5 19l-3.3-4.8M6.5 19l3.3-4.8M3.5 9l5 1" />
      </svg>
    </div>
  );
}

interface AuthPageProps {
  mode: AuthMode;
}

export function AuthPage({ mode }: AuthPageProps) {
  const {
    isAuthenticated,
    isInitializing,
    login,
    register: registerUser,
    sessionExpiredMessage,
    clearSessionExpiredMessage,
  } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const fromPath = (location.state as { from?: string } | null)?.from;
  const redirectTo = fromPath && fromPath.startsWith('/owner') ? fromPath : '/owner';

  const [formBannerError, setFormBannerError] = useState<string | null>(null);
  const [showLoginPassword, setShowLoginPassword] = useState(false);
  const [showRegPassword, setShowRegPassword] = useState(false);
  const [showRegConfirm, setShowRegConfirm] = useState(false);
  const { remainingSeconds, isCoolingDown, startCooldown, clearCooldown } = useRetryCooldown();

  const loginForm = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: {
      email: '',
      password: '',
    },
  });

  const registerForm = useForm<RegisterFormValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: {
      email: '',
      phone: '',
      password: '',
      confirmPassword: '',
    },
  });

  useEffect(() => {
    setFormBannerError(null);
    if (mode === 'login') {
      loginForm.setFocus('email');
    } else {
      registerForm.setFocus('email');
    }
  }, [mode, loginForm, registerForm]);

  if (isInitializing) {
    return (
      <div className="turf-grid-bg flex min-h-screen items-center justify-center bg-slate-50 p-4">
        <LoadingSpinner label="Đang kiểm tra phiên đăng nhập..." />
      </div>
    );
  }

  if (isAuthenticated) {
    return <Navigate to={redirectTo} replace />;
  }

  const handleTabChange = (nextMode: AuthMode) => {
    if (nextMode === mode) return;
    setFormBannerError(null);
    clearCooldown();
    if (sessionExpiredMessage) {
      clearSessionExpiredMessage();
    }
    navigate(nextMode === 'login' ? '/login' : '/register', {
      replace: true,
      state: location.state,
    });
  };

  const handleLoginSubmit = loginForm.handleSubmit(async (values) => {
    setFormBannerError(null);
    clearSessionExpiredMessage();
    try {
      await login({
        email: values.email.trim().toLowerCase(),
        password: values.password,
      });
      navigate(redirectTo, { replace: true });
    } catch (error) {
      const parsed = parseApiError(error);
      if (parsed.status === 401) {
        setFormBannerError('Email hoặc mật khẩu không đúng');
        return;
      }
      if (parsed.status === 400 && Object.keys(parsed.fieldErrors).length > 0) {
        let mappedAny = false;
        for (const [field, msg] of Object.entries(parsed.fieldErrors)) {
          if (field === 'email' || field === 'password') {
            loginForm.setError(field, { type: 'server', message: msg });
            mappedAny = true;
          }
        }
        if (!mappedAny) {
          setFormBannerError(parsed.message);
        }
        return;
      }
      if (parsed.status === 429 || parsed.status === 503) {
        startCooldown(parsed.retryAfterSeconds);
      }
      setFormBannerError(parsed.message);
    }
  });

  const handleRegisterSubmit = registerForm.handleSubmit(async (values) => {
    setFormBannerError(null);
    clearSessionExpiredMessage();
    try {
      await registerUser({
        email: values.email.trim().toLowerCase(),
        phone: values.phone,
        password: values.password,
      });
      navigate(redirectTo, { replace: true });
    } catch (error) {
      const parsed = parseApiError(error);
      if (parsed.status === 409) {
        registerForm.setError('email', {
          type: 'server',
          message: parsed.message || 'Email này đã được đăng ký',
        });
        return;
      }
      if (parsed.status === 400 && Object.keys(parsed.fieldErrors).length > 0) {
        let mappedAny = false;
        for (const [field, msg] of Object.entries(parsed.fieldErrors)) {
          if (field === 'email' || field === 'phone' || field === 'password') {
            registerForm.setError(field, { type: 'server', message: msg });
            mappedAny = true;
          }
        }
        if (!mappedAny) {
          setFormBannerError(parsed.message);
        }
        return;
      }
      if (parsed.status === 429 || parsed.status === 503) {
        startCooldown(parsed.retryAfterSeconds);
      }
      setFormBannerError(parsed.message);
    }
  });

  return (
    <div className="turf-grid-bg flex min-h-screen flex-col items-center justify-center bg-slate-50 px-4 py-8">
      <div className="w-full max-w-[440px]">
        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
          <div className="text-center">
            <SoccerPitchBadge />
            <h1 className="mt-4 text-xl font-bold tracking-tight text-slate-900 sm:text-2xl">
              Đặt Sân Bóng Mini
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Cổng quản lý dành cho chủ sân bóng
            </p>
          </div>

          <div className="mt-6">
            <Tabs
              items={AUTH_TABS}
              value={mode}
              onChange={handleTabChange}
              ariaLabel="Chọn đăng nhập hoặc đăng ký tài khoản chủ sân"
            />
          </div>

          {sessionExpiredMessage && !formBannerError && (
            <div
              role="status"
              className="mt-4 rounded-xl border border-peak-500/40 bg-peak-100 px-3.5 py-2.5 text-sm font-medium text-peak-800"
            >
              {sessionExpiredMessage}
            </div>
          )}

          {formBannerError && (
            <div
              role="alert"
              className="mt-4 rounded-xl border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm font-medium text-red-700"
            >
              {formBannerError}
            </div>
          )}

          {mode === 'login' ? (
            <form onSubmit={handleLoginSubmit} noValidate className="mt-5 space-y-4">
              <Input
                id="login-email"
                label="Email"
                type="email"
                inputMode="email"
                autoComplete="email"
                autoFocus
                placeholder="chu-san@example.com"
                error={loginForm.formState.errors.email?.message}
                {...loginForm.register('email')}
              />

              <Input
                id="login-password"
                label="Mật khẩu"
                type={showLoginPassword ? 'text' : 'password'}
                autoComplete="current-password"
                placeholder="Nhập mật khẩu của bạn"
                error={loginForm.formState.errors.password?.message}
                rightSlot={
                  <button
                    type="button"
                    onClick={() => setShowLoginPassword((prev) => !prev)}
                    aria-label={showLoginPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                    className="inline-flex h-10 w-10 items-center justify-center rounded-md text-slate-500 transition hover:bg-slate-100 hover:text-slate-700 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
                  >
                    <EyeIcon visible={showLoginPassword} />
                  </button>
                }
                {...loginForm.register('password')}
              />

              <Button
                type="submit"
                fullWidth
                loading={loginForm.formState.isSubmitting}
                disabled={isCoolingDown}
              >
                {loginForm.formState.isSubmitting
                  ? 'Đang đăng nhập...'
                  : isCoolingDown
                    ? `Vui lòng thử lại sau ${remainingSeconds}s`
                    : 'Đăng nhập'}
              </Button>

              <div className="rounded-xl border border-turf-200 bg-turf-50 px-3.5 py-2.5 text-xs text-turf-900">
                <span className="font-semibold">Tài khoản demo:</span>{' '}
                <span className="font-mono">demo@sanbong.vn</span> /{' '}
                <span className="font-mono">demo1234</span>
              </div>
            </form>
          ) : (
            <form onSubmit={handleRegisterSubmit} noValidate className="mt-5 space-y-4">
              <Input
                id="register-email"
                label="Email"
                type="email"
                inputMode="email"
                autoComplete="email"
                autoFocus
                placeholder="chu-san@example.com"
                error={registerForm.formState.errors.email?.message}
                {...registerForm.register('email')}
              />

              <Input
                id="register-phone"
                label="Số điện thoại"
                type="tel"
                inputMode="tel"
                autoComplete="tel"
                placeholder="0901 234 567"
                hint="Hỗ trợ định dạng 0901 234 567 hoặc +84 901 234 567"
                error={registerForm.formState.errors.phone?.message}
                {...registerForm.register('phone')}
              />

              <Input
                id="register-password"
                label="Mật khẩu"
                type={showRegPassword ? 'text' : 'password'}
                autoComplete="new-password"
                placeholder="Tối thiểu 8 ký tự"
                hint="Từ 8 ký tự đến tối đa 72 byte"
                error={registerForm.formState.errors.password?.message}
                rightSlot={
                  <button
                    type="button"
                    onClick={() => setShowRegPassword((prev) => !prev)}
                    aria-label={showRegPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                    className="inline-flex h-10 w-10 items-center justify-center rounded-md text-slate-500 transition hover:bg-slate-100 hover:text-slate-700 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
                  >
                    <EyeIcon visible={showRegPassword} />
                  </button>
                }
                {...registerForm.register('password')}
              />

              <Input
                id="register-confirm-password"
                label="Nhập lại mật khẩu"
                type={showRegConfirm ? 'text' : 'password'}
                autoComplete="new-password"
                placeholder="Nhập lại mật khẩu vừa tạo"
                error={registerForm.formState.errors.confirmPassword?.message}
                rightSlot={
                  <button
                    type="button"
                    onClick={() => setShowRegConfirm((prev) => !prev)}
                    aria-label={showRegConfirm ? 'Ẩn mật khẩu nhập lại' : 'Hiện mật khẩu nhập lại'}
                    className="inline-flex h-10 w-10 items-center justify-center rounded-md text-slate-500 transition hover:bg-slate-100 hover:text-slate-700 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
                  >
                    <EyeIcon visible={showRegConfirm} />
                  </button>
                }
                {...registerForm.register('confirmPassword')}
              />

              <Button
                type="submit"
                fullWidth
                loading={registerForm.formState.isSubmitting}
                disabled={isCoolingDown}
              >
                {registerForm.formState.isSubmitting
                  ? 'Đang tạo tài khoản...'
                  : isCoolingDown
                    ? `Vui lòng thử lại sau ${remainingSeconds}s`
                    : 'Tạo tài khoản chủ sân'}
              </Button>
            </form>
          )}
        </div>

        <p className="mt-5 text-center text-xs text-slate-500">
          Bạn là khách muốn đặt sân?{' '}
          <Link
            to="/v/san-demo"
            className="font-semibold text-turf-700 underline-offset-2 hover:text-turf-800 hover:underline"
          >
            Mở trang đặt sân demo
          </Link>
        </p>
      </div>
    </div>
  );
}
