import { useEffect, useState, type MouseEvent, type ReactNode } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { useCurrentVenue } from '../hooks/useCurrentVenue';
import { useOwnerUnseenBookingCount } from '../hooks/useOwnerData';
import { useUnsavedChanges } from '../hooks/useUnsavedChanges';
import { formatPhoneDisplay } from '../utils/phone';
import { ConfirmModal } from './ui/ConfirmModal';

interface NavItem {
  to: string;
  label: string;
  end: boolean;
  icon: ReactNode;
}

const NAV_ITEMS: NavItem[] = [
  {
    to: '/owner',
    label: 'Lịch',
    end: true,
    icon: (
      <svg className="h-5 w-5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
        <rect x="3" y="4" width="18" height="18" rx="2" />
        <path strokeLinecap="round" d="M16 2v4M8 2v4M3 10h18" />
      </svg>
    ),
  },
  {
    to: '/owner/pitches',
    label: 'Sân',
    end: false,
    icon: (
      <svg className="h-5 w-5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
        <rect x="3" y="5" width="18" height="14" rx="2" />
        <path d="M12 5v14M3 9h3v6H3M21 9h-3v6h3" />
        <circle cx="12" cy="12" r="2.2" />
      </svg>
    ),
  },
  {
    to: '/owner/opening-hours',
    label: 'Giờ mở cửa',
    end: false,
    icon: (
      <svg className="h-5 w-5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
        <circle cx="12" cy="12" r="9" />
        <path strokeLinecap="round" strokeLinejoin="round" d="M12 7v5l3 2" />
      </svg>
    ),
  },
  {
    to: '/owner/pricing',
    label: 'Bảng giá',
    end: false,
    icon: (
      <svg className="h-5 w-5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
        <path
          strokeLinecap="round"
          strokeLinejoin="round"
          d="M12 2v20M17 5H9.5a3.5 3.5 0 000 7h5a3.5 3.5 0 010 7H6"
        />
      </svg>
    ),
  },
  {
    to: '/owner/settings',
    label: 'Cài đặt',
    end: false,
    icon: (
      <svg className="h-5 w-5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
        <circle cx="12" cy="12" r="3" />
        <path
          strokeLinecap="round"
          strokeLinejoin="round"
          d="M19.4 15a1.65 1.65 0 00.33 1.82l.06.06a2 2 0 01-2.83 2.83l-.06-.06a1.65 1.65 0 00-1.82-.33 1.65 1.65 0 00-1 1.51V21a2 2 0 01-4 0v-.09A1.65 1.65 0 009 19.4a1.65 1.65 0 00-1.82.33l-.06.06a2 2 0 01-2.83-2.83l.06-.06a1.65 1.65 0 00.33-1.82 1.65 1.65 0 00-1.51-1H3a2 2 0 010-4h.09A1.65 1.65 0 004.6 9a1.65 1.65 0 00-.33-1.82l-.06-.06a2 2 0 012.83-2.83l.06.06a1.65 1.65 0 001.82.33H9a1.65 1.65 0 001-1.51V3a2 2 0 014 0v.09a1.65 1.65 0 001 1.51 1.65 1.65 0 001.82-.33l.06-.06a2 2 0 012.83 2.83l-.06.06a1.65 1.65 0 00-.33 1.82V9c.26.6.85 1 1.51 1H21a2 2 0 010 4h-.09a1.65 1.65 0 00-1.51 1z"
        />
      </svg>
    ),
  },
];

type PendingLeaveAction =
  | { type: 'navigate'; to: string }
  | { type: 'logout' }
  | { type: 'switchVenue'; venueId: number };

export function OwnerLayout() {
  const { user, logout } = useAuth();
  const { venues, currentVenue, selectVenue, isLoading } = useCurrentVenue();
  const { hasUnsavedChanges, setHasUnsavedChanges } = useUnsavedChanges();
  const unseenQuery = useOwnerUnseenBookingCount(currentVenue?.id);
  const unseenCount = unseenQuery.data?.count ?? 0;
  const navigate = useNavigate();
  const location = useLocation();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [pendingLeave, setPendingLeave] = useState<PendingLeaveAction | null>(null);

  useEffect(() => {
    if (!mobileMenuOpen) return;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setMobileMenuOpen(false);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [mobileMenuOpen]);

  const performLogout = () => {
    setHasUnsavedChanges(false);
    logout();
    navigate('/login', { replace: true });
  };

  const handleLogout = () => {
    if (hasUnsavedChanges) {
      setPendingLeave({ type: 'logout' });
      return;
    }
    performLogout();
  };

  const handleVenueChange = (nextVenueId: number) => {
    if (currentVenue && nextVenueId === currentVenue.id) return;
    if (hasUnsavedChanges) {
      setPendingLeave({ type: 'switchVenue', venueId: nextVenueId });
      return;
    }
    selectVenue(nextVenueId);
  };

  const handleNavClick = (event: MouseEvent<HTMLAnchorElement>, targetTo: string) => {
    setMobileMenuOpen(false);
    if (hasUnsavedChanges && location.pathname !== targetTo) {
      event.preventDefault();
      setPendingLeave({ type: 'navigate', to: targetTo });
    }
  };

  const handleConfirmLeave = () => {
    if (!pendingLeave) return;
    const action = pendingLeave;
    setPendingLeave(null);
    setHasUnsavedChanges(false);
    if (action.type === 'navigate') {
      navigate(action.to);
    } else if (action.type === 'logout') {
      logout();
      navigate('/login', { replace: true });
    } else if (action.type === 'switchVenue') {
      selectVenue(action.venueId);
    }
  };

  const formattedPhone = formatPhoneDisplay(user?.phone);

  const sidebarContent = (
    <div className="flex h-full flex-col bg-white">
      <div className="flex h-16 items-center gap-3 border-b border-slate-200 px-5">
        <span className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-turf-700 text-sm font-bold text-white">
          SB
        </span>
        <div className="min-w-0">
          <p className="truncate text-sm font-bold text-slate-900">Sân Bóng Mini</p>
          <p className="truncate text-xs text-slate-500">Quản lý đặt sân</p>
        </div>
      </div>

      <nav aria-label="Điều hướng chủ sân" className="flex-1 space-y-1 overflow-y-auto px-3 py-4">
        {NAV_ITEMS.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            end={item.end}
            onClick={(e) => handleNavClick(e, item.to)}
            className={({ isActive }) =>
              `flex min-h-[44px] items-center gap-3 rounded-lg px-3 py-2.5 text-sm transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                isActive
                  ? 'bg-turf-100 font-semibold text-turf-800'
                  : 'font-medium text-slate-600 hover:bg-slate-100 hover:text-slate-900'
              }`
            }
          >
            {item.icon}
            <span>{item.label}</span>
            {item.to === '/owner' && unseenCount > 0 && (
              <span
                aria-label={`${unseenCount} lượt đặt mới chưa xem`}
                className="ml-auto inline-flex min-w-[22px] items-center justify-center rounded-full bg-peak-500 px-1.5 py-0.5 text-[11px] font-bold text-white tabular-nums"
              >
                {unseenCount > 99 ? '99+' : unseenCount}
              </span>
            )}
          </NavLink>
        ))}
      </nav>

      <div className="border-t border-slate-200 bg-slate-50/70 px-4 py-3.5">
        {!isLoading && venues.length === 0 && (
          <div className="mb-3 rounded-lg border border-peak-500/40 bg-peak-100/70 px-2.5 py-2 text-[11px] font-medium text-peak-800">
            Chưa có cụm sân — hãy tạo cụm sân đầu tiên để kích hoạt link đặt sân.
          </div>
        )}
        <p className="text-[11px] font-medium uppercase tracking-wide text-slate-500">Đang đăng nhập</p>
        <p className="mt-0.5 truncate text-xs font-semibold text-slate-900" title={user?.email ?? ''}>
          {user?.email ?? '—'}
        </p>
        {formattedPhone && (
          <p className="mt-0.5 truncate text-xs text-slate-500 tabular-nums">{formattedPhone}</p>
        )}
      </div>
    </div>
  );

  return (
    <div className="flex min-h-screen bg-slate-50">
      {/* Desktop sidebar */}
      <aside className="hidden w-60 shrink-0 border-r border-slate-200 bg-white lg:fixed lg:inset-y-0 lg:left-0 lg:block">
        {sidebarContent}
      </aside>

      {/* Mobile drawer */}
      {mobileMenuOpen && (
        <div className="fixed inset-0 z-40 flex lg:hidden" role="dialog" aria-modal="true" aria-label="Menu điều hướng">
          <div
            className="fixed inset-0 bg-slate-900/45"
            aria-hidden="true"
            onClick={() => setMobileMenuOpen(false)}
          />
          <div className="relative z-10 flex w-72 max-w-[85vw] flex-col bg-white shadow-xl">
            <button
              type="button"
              onClick={() => setMobileMenuOpen(false)}
              aria-label="Đóng menu"
              className="absolute top-2.5 right-2.5 inline-flex h-11 w-11 items-center justify-center rounded-lg text-slate-500 hover:bg-slate-100 hover:text-slate-900 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
            >
              <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
              </svg>
            </button>
            {sidebarContent}
          </div>
        </div>
      )}

      {/* Main area */}
      <div className="flex min-w-0 flex-1 flex-col lg:pl-60">
        <header className="sticky top-0 z-20 flex h-16 items-center justify-between gap-3 border-b border-slate-200 bg-white px-4 sm:px-6">
          <div className="flex min-w-0 items-center gap-2.5">
            <button
              type="button"
              onClick={() => setMobileMenuOpen(true)}
              aria-label="Mở menu điều hướng"
              className="inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-lg border border-slate-200 text-slate-700 hover:bg-slate-100 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none lg:hidden"
            >
              <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <path strokeLinecap="round" d="M4 6h16M4 12h16M4 18h16" />
              </svg>
            </button>

            <div className="flex min-w-0 items-center gap-2.5">
              {isLoading ? (
                <span className="text-sm font-medium text-slate-500">Đang tải cụm sân...</span>
              ) : venues.length > 1 && currentVenue ? (
                <select
                  aria-label="Chọn cụm sân đang quản lý"
                  value={currentVenue.id}
                  onChange={(e) => handleVenueChange(Number(e.target.value))}
                  className="min-h-[44px] max-w-[220px] truncate rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-bold text-slate-900 focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none sm:max-w-[280px]"
                >
                  {venues.map((v) => (
                    <option key={v.id} value={v.id}>
                      {v.name}
                    </option>
                  ))}
                </select>
              ) : (
                <h1 className="truncate text-base font-bold text-slate-900 sm:text-lg">
                  {currentVenue?.name ?? 'Khởi tạo cụm sân'}
                </h1>
              )}

              {currentVenue?.slug && (
                <Link
                  to={`/v/${currentVenue.slug}`}
                  onClick={(e) => handleNavClick(e, `/v/${currentVenue.slug}`)}
                  className="hidden shrink-0 items-center rounded-full border border-turf-200 bg-turf-50 px-2.5 py-0.5 text-xs font-semibold text-turf-800 transition hover:bg-turf-100 sm:inline-flex"
                >
                  /v/{currentVenue.slug}
                </Link>
              )}
            </div>
          </div>

          <div className="flex shrink-0 items-center gap-2.5 sm:gap-3">
            <span className="sr-only" aria-live="polite">
              {unseenCount > 0 ? `Có ${unseenCount} lượt đặt mới chưa xem` : ''}
            </span>
            {currentVenue && unseenCount > 0 && (
              <Link
                to="/owner"
                onClick={(e) => handleNavClick(e, '/owner')}
                className="inline-flex min-h-[44px] items-center gap-2 rounded-full border border-peak-500/40 bg-peak-100 px-3 py-1.5 text-xs font-semibold text-peak-800 transition hover:bg-amber-200/70 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
              >
                <span aria-hidden="true" className="h-2 w-2 shrink-0 rounded-full bg-peak-500" />
                <span className="tabular-nums sm:hidden">{unseenCount > 99 ? '99+' : unseenCount} mới</span>
                <span className="hidden tabular-nums sm:inline">
                  {unseenCount > 99 ? '99+' : unseenCount} lượt đặt mới
                </span>
              </Link>
            )}
            <span
              className="hidden max-w-[220px] truncate text-sm font-medium text-slate-600 md:inline"
              title={user?.email ?? ''}
            >
              {user?.email}
            </span>
            <button
              type="button"
              onClick={handleLogout}
              className="inline-flex min-h-[44px] items-center justify-center rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
            >
              Đăng xuất
            </button>
          </div>
        </header>

        <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6">
          <Outlet />
        </main>
      </div>

      <ConfirmModal
        open={Boolean(pendingLeave)}
        title="Bạn có thay đổi chưa lưu"
        description={
          <p>
            {pendingLeave?.type === 'logout'
              ? 'Trang hiện tại có thay đổi chưa được lưu. Nếu đăng xuất ngay bây giờ, các chỉnh sửa chưa lưu sẽ bị mất.'
              : pendingLeave?.type === 'switchVenue'
                ? 'Trang hiện tại có thay đổi chưa được lưu. Nếu chuyển sang cụm sân khác, các chỉnh sửa chưa lưu sẽ bị mất.'
                : 'Trang hiện tại có thay đổi chưa được lưu. Nếu rời khỏi trang này, các chỉnh sửa chưa lưu sẽ bị mất.'}
          </p>
        }
        confirmLabel={
          pendingLeave?.type === 'logout'
            ? 'Vẫn đăng xuất'
            : pendingLeave?.type === 'switchVenue'
              ? 'Vẫn chuyển cụm sân'
              : 'Rời trang'
        }
        cancelLabel="Ở lại tiếp tục chỉnh sửa"
        danger
        onConfirm={handleConfirmLeave}
        onClose={() => setPendingLeave(null)}
      />
    </div>
  );
}
