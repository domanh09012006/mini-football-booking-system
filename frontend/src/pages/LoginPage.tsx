import { useState, type FormEvent } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { loginApi } from '../api/auth';
import { extractApiErrorMessage } from '../api/client';
import { ErrorBanner } from '../components/ErrorBanner';
import { useAuth } from '../hooks/useAuth';

export function LoginPage() {
  const { isAuthenticated, setSession } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = (location.state as { from?: string } | null)?.from || '/owner';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (isAuthenticated) {
    return <Navigate to="/owner" replace />;
  }

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const result = await loginApi({ email, password });
      setSession(result);
      navigate(redirectTo, { replace: true });
    } catch (err) {
      setError(extractApiErrorMessage(err, 'Đăng nhập thất bại'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col justify-center bg-slate-50 px-4 py-12">
      <div className="mx-auto w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <div className="text-center">
          <span className="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-turf-700 text-base font-bold text-white">
            SB
          </span>
          <h1 className="mt-3 text-xl font-bold text-slate-900">Đăng nhập chủ sân</h1>
          <p className="mt-1 text-sm text-slate-600">Quản lý lịch đặt sân, danh sách sân và bảng giá</p>
        </div>

        <div className="mt-5 rounded-xl border border-turf-200 bg-turf-50 p-3 text-xs text-turf-900">
          <p className="font-semibold">Tài khoản demo:</p>
          <p className="mt-0.5 font-mono">demo@sanbong.vn / demo1234</p>
        </div>

        {error && (
          <div className="mt-4">
            <ErrorBanner title="Đăng nhập thất bại" message={error} />
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          <div>
            <label htmlFor="login-email" className="block text-xs font-semibold uppercase tracking-wide text-slate-600">
              Email
            </label>
            <input
              id="login-email"
              type="email"
              required
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="demo@sanbong.vn"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-turf-600 focus:ring-2 focus:ring-turf-200 focus:outline-none"
            />
          </div>

          <div>
            <label htmlFor="login-password" className="block text-xs font-semibold uppercase tracking-wide text-slate-600">
              Mật khẩu
            </label>
            <input
              id="login-password"
              type="password"
              required
              autoComplete="current-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="••••••••"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-turf-600 focus:ring-2 focus:ring-turf-200 focus:outline-none"
            />
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="w-full rounded-xl bg-turf-700 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-turf-800 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {submitting ? 'Đang đăng nhập...' : 'Đăng nhập'}
          </button>
        </form>

        <div className="mt-6 flex items-center justify-between border-t border-slate-100 pt-4 text-xs text-slate-600">
          <Link to="/v/san-demo" className="font-medium text-turf-700 hover:underline">
            ← Trang khách đặt sân
          </Link>
          <Link to="/register" className="font-semibold text-turf-700 hover:underline">
            Đăng ký tài khoản mới
          </Link>
        </div>
      </div>
    </div>
  );
}
