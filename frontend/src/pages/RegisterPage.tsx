import { useState, type FormEvent } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { registerApi } from '../api/auth';
import { extractApiErrorMessage } from '../api/client';
import { ErrorBanner } from '../components/ErrorBanner';
import { useAuth } from '../hooks/useAuth';

export function RegisterPage() {
  const { isAuthenticated, setSession } = useAuth();
  const navigate = useNavigate();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (isAuthenticated) {
    return <Navigate to="/owner" replace />;
  }

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (password !== confirmPassword) {
      setError('Mật khẩu xác nhận không khớp.');
      return;
    }
    setError(null);
    setSubmitting(true);
    try {
      const result = await registerApi({ email, password });
      setSession(result);
      navigate('/owner', { replace: true });
    } catch (err) {
      setError(extractApiErrorMessage(err, 'Đăng ký thất bại'));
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
          <h1 className="mt-3 text-xl font-bold text-slate-900">Đăng ký tài khoản chủ sân</h1>
          <p className="mt-1 text-sm text-slate-600">Tạo tài khoản chủ sân mới để quản lý cụm sân bóng</p>
        </div>

        {error && (
          <div className="mt-4">
            <ErrorBanner title="Đăng ký thất bại" message={error} />
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          <div>
            <label htmlFor="reg-email" className="block text-xs font-semibold uppercase tracking-wide text-slate-600">
              Email
            </label>
            <input
              id="reg-email"
              type="email"
              required
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="chusan@example.com"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-turf-600 focus:ring-2 focus:ring-turf-200 focus:outline-none"
            />
          </div>

          <div>
            <label htmlFor="reg-password" className="block text-xs font-semibold uppercase tracking-wide text-slate-600">
              Mật khẩu (tối thiểu 6 ký tự)
            </label>
            <input
              id="reg-password"
              type="password"
              required
              minLength={6}
              autoComplete="new-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-turf-600 focus:ring-2 focus:ring-turf-200 focus:outline-none"
            />
          </div>

          <div>
            <label htmlFor="reg-confirm" className="block text-xs font-semibold uppercase tracking-wide text-slate-600">
              Xác nhận mật khẩu
            </label>
            <input
              id="reg-confirm"
              type="password"
              required
              minLength={6}
              autoComplete="new-password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-turf-600 focus:ring-2 focus:ring-turf-200 focus:outline-none"
            />
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="w-full rounded-xl bg-turf-700 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-turf-800 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {submitting ? 'Đang tạo tài khoản...' : 'Đăng ký'}
          </button>
        </form>

        <div className="mt-6 flex items-center justify-between border-t border-slate-100 pt-4 text-xs text-slate-600">
          <Link to="/v/san-demo" className="font-medium text-turf-700 hover:underline">
            ← Trang khách đặt sân
          </Link>
          <Link to="/login" className="font-semibold text-turf-700 hover:underline">
            Đã có tài khoản? Đăng nhập
          </Link>
        </div>
      </div>
    </div>
  );
}
