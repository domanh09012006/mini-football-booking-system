import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';

const NAV_ITEMS = [
  { to: '/owner', label: 'Lưới lịch ngày', end: true },
  { to: '/owner/pitches', label: 'Danh sách sân', end: false },
  { to: '/owner/pricing', label: 'Bảng giá', end: false },
];

export function OwnerLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-turf-800 bg-turf-800 text-white shadow-xs">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-3 sm:px-6">
          <div className="flex items-center gap-3">
            <span className="inline-flex h-9 w-9 items-center justify-center rounded-lg bg-turf-600 text-sm font-bold">
              SB
            </span>
            <div>
              <h1 className="text-base font-bold leading-tight">Quản Lý Cụm Sân</h1>
              <p className="text-xs text-turf-100">{user?.email}</p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <Link
              to="/v/san-demo"
              className="rounded-lg border border-turf-500/60 bg-turf-700/70 px-3 py-1.5 text-xs font-medium text-white transition hover:bg-turf-700"
            >
              Trang khách (/v/san-demo)
            </Link>
            <button
              type="button"
              onClick={handleLogout}
              className="rounded-lg bg-white px-3 py-1.5 text-xs font-semibold text-turf-900 transition hover:bg-turf-50"
            >
              Đăng xuất
            </button>
          </div>
        </div>

        <nav className="border-t border-turf-700/80 bg-turf-900/40">
          <div className="mx-auto flex max-w-7xl gap-1 overflow-x-auto px-4 sm:px-6">
            {NAV_ITEMS.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                className={({ isActive }) =>
                  `whitespace-nowrap border-b-2 px-3 py-2.5 text-sm font-medium transition ${
                    isActive
                      ? 'border-white text-white'
                      : 'border-transparent text-turf-100 hover:border-turf-400 hover:text-white'
                  }`
                }
              >
                {item.label}
              </NavLink>
            ))}
          </div>
        </nav>
      </header>

      <main className="mx-auto max-w-7xl px-4 py-6 sm:px-6">
        <Outlet />
      </main>
    </div>
  );
}
