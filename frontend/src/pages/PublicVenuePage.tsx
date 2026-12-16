import { Link, useParams } from 'react-router-dom';
import { parseApiError } from '../api/client';
import { ErrorBanner } from '../components/ErrorBanner';
import { LoadingSpinner } from '../components/LoadingSpinner';
import { usePublicVenue } from '../hooks/usePublicVenue';
import { formatPhoneDisplay } from '../utils/phone';

export function PublicVenuePage() {
  const { slug } = useParams<{ slug: string }>();
  const venueQuery = usePublicVenue(slug);

  if (venueQuery.isLoading) {
    return (
      <div className="turf-grid-bg flex min-h-screen items-center justify-center bg-slate-50 px-4">
        <LoadingSpinner label="Đang tải thông tin cụm sân..." />
      </div>
    );
  }

  if (venueQuery.isError) {
    const parsed = parseApiError(venueQuery.error);
    if (parsed.status === 404) {
      return (
        <div className="turf-grid-bg flex min-h-screen items-center justify-center bg-slate-50 px-4 py-12">
          <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-8 text-center shadow-sm">
            <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-full bg-slate-100 text-slate-500">
              <svg className="h-7 w-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
                <circle cx="11" cy="11" r="7" />
                <path strokeLinecap="round" d="M21 21l-4.35-4.35M8.5 8.5l5 5M13.5 8.5l-5 5" />
              </svg>
            </div>
            <p className="mt-4 text-xs font-bold tracking-wider text-slate-400 uppercase">404 • Không tìm thấy</p>
            <h1 className="mt-1 text-xl font-bold text-slate-900">Không tìm thấy cụm sân này</h1>
            <p className="mt-2 text-sm text-slate-600">
              Đường dẫn <span className="font-mono font-semibold text-slate-800">/v/{slug}</span> không tồn tại hoặc chưa được kích hoạt.
            </p>
            <div className="mt-6 flex flex-col gap-2.5 sm:flex-row sm:justify-center">
              <Link
                to="/v/san-demo"
                className="inline-flex min-h-[44px] items-center justify-center rounded-lg bg-turf-700 px-4 text-sm font-semibold text-white transition hover:bg-turf-800"
              >
                Xem cụm sân demo
              </Link>
              <Link
                to="/login"
                className="inline-flex min-h-[44px] items-center justify-center rounded-lg border border-slate-300 bg-white px-4 text-sm font-semibold text-slate-700 transition hover:bg-slate-50"
              >
                Đăng nhập chủ sân
              </Link>
            </div>
          </div>
        </div>
      );
    }

    return (
      <div className="min-h-screen bg-slate-50 px-4 py-12">
        <div className="mx-auto max-w-lg">
          <ErrorBanner
            title="Không thể tải thông tin cụm sân"
            message={parsed.message}
            onRetry={() => venueQuery.refetch()}
          />
        </div>
      </div>
    );
  }

  const venue = venueQuery.data;
  if (!venue) {
    return null;
  }

  const formattedPhone = formatPhoneDisplay(venue.phone);

  return (
    <div className="turf-grid-bg flex min-h-screen flex-col justify-between bg-slate-50 px-4 py-8">
      <main className="mx-auto w-full max-w-lg space-y-5">
        {/* Venue Header Card */}
        <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-start justify-between gap-3">
            <div className="min-w-0">
              <span className="inline-flex rounded-full border border-turf-200 bg-turf-50 px-2.5 py-0.5 text-xs font-semibold text-turf-800">
                /v/{venue.slug}
              </span>
              <h1 className="mt-2.5 text-2xl font-bold tracking-tight text-slate-900">{venue.name}</h1>
            </div>
            <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-turf-700 text-white">
              <svg className="h-6 w-6" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
                <circle cx="12" cy="12" r="9" />
                <path strokeLinecap="round" strokeLinejoin="round" d="M12 7.5l3.5 2.5-1.3 4.2H9.8L8.5 10 12 7.5z" />
              </svg>
            </div>
          </div>

          {venue.address && (
            <div className="mt-4 flex items-start gap-2.5 text-sm text-slate-600">
              <svg className="mt-0.5 h-5 w-5 shrink-0 text-slate-400" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
                <path strokeLinecap="round" strokeLinejoin="round" d="M12 21s7-5.5 7-11a7 7 0 10-14 0c0 5.5 7 11 7 11z" />
                <circle cx="12" cy="10" r="2.5" />
              </svg>
              <span>{venue.address}</span>
            </div>
          )}

          {venue.phone && (
            <div className="mt-5">
              <a
                href={`tel:${venue.phone}`}
                className="inline-flex min-h-[48px] w-full items-center justify-center gap-2 rounded-lg bg-turf-700 px-4 py-3 text-sm font-semibold text-white shadow-xs transition hover:bg-turf-800 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:ring-offset-2 focus-visible:outline-none"
              >
                <svg className="h-5 w-5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                  <path
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    d="M22 16.92v3a2 2 0 01-2.18 2 19.79 19.79 0 01-8.63-3.07 19.5 19.5 0 01-6-6 19.79 19.79 0 01-3.07-8.67A2 2 0 014.11 2h3a2 2 0 012 1.72c.127.96.362 1.903.7 2.81a2 2 0 01-.45 2.11L8.09 9.91a16 16 0 006 6l1.27-1.27a2 2 0 012.11-.45c.907.338 1.85.573 2.81.7A2 2 0 0122 16.92z"
                  />
                </svg>
                <span className="tabular-nums">Gọi đặt sân • {formattedPhone}</span>
              </a>
            </div>
          )}
        </section>

        {/* Under Construction Banner */}
        <section className="rounded-2xl border border-peak-500/40 bg-peak-100/80 p-6 text-center shadow-2xs">
          <span className="inline-flex rounded-full bg-white px-3 py-1 text-xs font-bold text-peak-800 shadow-2xs">
            Sắp ra mắt
          </span>
          <h2 className="mt-3 text-lg font-bold text-slate-900">Trang đặt sân đang được xây dựng</h2>
          <p className="mt-1.5 text-sm leading-relaxed text-slate-700">
            Tính năng xem giờ trống và đặt sân trực tuyến sẽ sớm hoạt động. Hiện tại bạn có thể gọi trực tiếp số điện thoại phía trên để đặt sân nhanh.
          </p>
        </section>

        {/* Basic Venue Policy Summary */}
        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
          <h3 className="text-sm font-bold text-slate-900">Quy định chung của cụm sân</h3>
          <dl className="mt-3 space-y-2 text-sm">
            <div className="flex items-center justify-between gap-2">
              <dt className="text-slate-600">Hủy miễn phí trước</dt>
              <dd className="font-semibold text-slate-900 tabular-nums">{venue.cancelBeforeHours} giờ</dd>
            </div>
            <div className="flex items-center justify-between gap-2">
              <dt className="text-slate-600">Đặt trước tối thiểu</dt>
              <dd className="font-semibold text-slate-900 tabular-nums">{venue.minNoticeMin} phút</dd>
            </div>
            <div className="flex items-center justify-between gap-2">
              <dt className="text-slate-600">Đặt trước tối đa</dt>
              <dd className="font-semibold text-slate-900 tabular-nums">{venue.maxAdvanceDays} ngày</dd>
            </div>
          </dl>
        </section>
      </main>

      <footer className="mx-auto mt-8 w-full max-w-lg text-center text-xs text-slate-500">
        Bạn là chủ cụm sân?{' '}
        <Link to="/login" className="font-semibold text-turf-700 hover:text-turf-800 hover:underline">
          Đăng nhập quản lý
        </Link>
      </footer>
    </div>
  );
}
