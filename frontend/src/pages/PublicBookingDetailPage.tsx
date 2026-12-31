import { useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { parseApiError } from '../api/client';
import { ErrorBanner } from '../components/ErrorBanner';
import { StatusBadge } from '../components/StatusBadge';
import { Button } from '../components/ui/Button';
import { ConfirmModal } from '../components/ui/ConfirmModal';
import { useCancelPublicBooking, usePublicBookingDetail } from '../hooks/usePublicVenue';
import { useRetryCooldown } from '../hooks/useRetryCooldown';
import { formatPitchType, formatVnd } from '../utils/format';
import { formatPhoneDisplay } from '../utils/phone';
import { formatVnBookingDateFromIso, formatVnCancelDeadline } from '../utils/vietnamTime';

interface BookingDetailLocationState {
  justBooked?: boolean;
}

export function PublicBookingDetailPage() {
  const { cancelToken } = useParams<{ cancelToken: string }>();
  const location = useLocation();
  const justBooked = Boolean((location.state as BookingDetailLocationState | null)?.justBooked);

  const bookingQuery = usePublicBookingDetail(cancelToken);
  const cancelMutation = useCancelPublicBooking(cancelToken);

  const [copied, setCopied] = useState(false);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [justCancelled, setJustCancelled] = useState(false);
  const [cancelError, setCancelError] = useState<{ message: string; venuePhone?: string } | null>(null);
  const {
    remainingSeconds: actionCooldownSec,
    isCoolingDown: isActionCoolingDown,
    startCooldown: startActionCooldown,
  } = useRetryCooldown();
  const {
    remainingSeconds: viewCooldownSec,
    isCoolingDown: isViewCoolingDown,
    startCooldown: startViewCooldown,
  } = useRetryCooldown();

  const viewErrorParsed = bookingQuery.isError ? parseApiError(bookingQuery.error) : null;

  useEffect(() => {
    if (!viewErrorParsed) return;
    if (viewErrorParsed.status === 429 || viewErrorParsed.status === 503) {
      startViewCooldown(viewErrorParsed.retryAfterSeconds);
    }
  }, [viewErrorParsed?.status, viewErrorParsed?.retryAfterSeconds, startViewCooldown]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (!copied) return;
    const timer = window.setTimeout(() => setCopied(false), 2500);
    return () => window.clearTimeout(timer);
  }, [copied]);

  const handleCopyLink = async () => {
    const shareUrl = window.location.href;
    try {
      await navigator.clipboard.writeText(shareUrl);
      setCopied(true);
    } catch {
      const textarea = document.createElement('textarea');
      textarea.value = shareUrl;
      textarea.setAttribute('readonly', '');
      textarea.style.position = 'fixed';
      textarea.style.left = '-9999px';
      document.body.appendChild(textarea);
      textarea.select();
      try {
        document.execCommand('copy');
        setCopied(true);
      } finally {
        document.body.removeChild(textarea);
      }
    }
  };

  const handleConfirmCancel = async () => {
    setCancelError(null);
    try {
      await cancelMutation.mutateAsync();
      setConfirmOpen(false);
      setJustCancelled(true);
    } catch (error) {
      setConfirmOpen(false);
      const parsed = parseApiError(error);
      if (parsed.status === 429 || parsed.status === 503) {
        startActionCooldown(parsed.retryAfterSeconds);
      }
      setCancelError({
        message: parsed.message,
        venuePhone: parsed.venuePhone,
      });
      if (parsed.status === 409) {
        void bookingQuery.refetch();
      }
    }
  };

  if (bookingQuery.isLoading) {
    return (
      <div className="min-h-screen bg-slate-50 px-4 py-6">
        <div className="mx-auto w-full max-w-lg space-y-4" aria-busy="true" aria-label="Đang tải chi tiết lượt đặt">
          <div className="h-14 animate-pulse rounded-xl bg-white shadow-xs" />
          <div className="h-56 animate-pulse rounded-xl bg-white shadow-xs" />
          <div className="h-28 animate-pulse rounded-xl bg-white shadow-xs" />
          <div className="h-12 animate-pulse rounded-lg bg-slate-200" />
        </div>
      </div>
    );
  }

  if (bookingQuery.isError) {
    const parsed = viewErrorParsed ?? parseApiError(bookingQuery.error);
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
            <h1 className="mt-1 text-xl font-bold text-slate-900">Không tìm thấy lượt đặt</h1>
            <p className="mt-2 text-sm leading-relaxed text-slate-600">
              Đường link bạn mở không tồn tại hoặc không chính xác. Vui lòng kiểm tra lại đường link đã lưu hoặc liên hệ trực tiếp cụm sân.
            </p>
            <div className="mt-6">
              <Link
                to="/v/san-demo"
                className="inline-flex min-h-[44px] w-full items-center justify-center rounded-lg bg-turf-700 px-4 text-sm font-semibold text-white transition hover:bg-turf-800 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
              >
                Về trang đặt sân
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
            title="Không thể tải thông tin lượt đặt"
            message={parsed.message}
            onRetry={() => bookingQuery.refetch()}
            retryDisabled={isViewCoolingDown}
            retryLabel={isViewCoolingDown ? `Thử lại sau ${viewCooldownSec}s` : 'Thử lại'}
          />
        </div>
      </div>
    );
  }

  const booking = bookingQuery.data;
  if (!booking) {
    return null;
  }

  const formattedVenuePhone = formatPhoneDisplay(booking.venue.phone);
  const callPhone = cancelError?.venuePhone || booking.venue.phone;
  const formattedCallPhone = formatPhoneDisplay(callPhone);
  const dateLabel = formatVnBookingDateFromIso(booking.startAt);
  const deadlineLabel = formatVnCancelDeadline(booking.cancelDeadline);
  const isCancelled = booking.status === 'CANCELLED';

  return (
    <div className="min-h-screen bg-slate-50 pb-12">
      {/* Sticky Header */}
      <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur-sm">
        <div className="mx-auto flex h-14 max-w-lg items-center justify-between px-4">
          <Link
            to={`/v/${booking.venue.slug}`}
            className="flex min-w-0 items-center gap-2.5 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
          >
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-turf-700 text-white">
              <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9">
                <circle cx="12" cy="12" r="9" />
                <path strokeLinecap="round" strokeLinejoin="round" d="M12 7.5l3.5 2.5-1.3 4.2H9.8L8.5 10 12 7.5z" />
              </svg>
            </div>
            <span className="truncate text-base font-bold tracking-tight text-slate-900">
              Sân Bóng Mini
            </span>
          </Link>
          {booking.venue.phone && (
            <a
              href={`tel:${booking.venue.phone}`}
              aria-label={`Gọi ${formattedVenuePhone}`}
              className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-turf-700 transition hover:bg-turf-50 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
            >
              <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  d="M22 16.92v3a2 2 0 01-2.18 2 19.79 19.79 0 01-8.63-3.07 19.5 19.5 0 01-6-6 19.79 19.79 0 01-3.07-8.67A2 2 0 014.11 2h3a2 2 0 012 1.72c.127.96.362 1.903.7 2.81a2 2 0 01-.45 2.11L8.09 9.91a16 16 0 006 6l1.27-1.27a2 2 0 012.11-.45c.907.338 1.85.573 2.81.7A2 2 0 0122 16.92z"
                />
              </svg>
            </a>
          )}
        </div>
      </header>

      <main className="mx-auto w-full max-w-lg space-y-5 px-4 pt-5">
        {/* Success Banner (A4) */}
        {justBooked && booking.status === 'CONFIRMED' && (
          <section className="flex flex-col items-center rounded-2xl border border-turf-200 bg-turf-50 px-5 py-6 text-center shadow-xs">
            <div className="mb-3 flex h-14 w-14 items-center justify-center rounded-full bg-turf-100 text-turf-700">
              <svg className="h-8 w-8" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
                <path strokeLinecap="round" strokeLinejoin="round" d="M5 13l4 4L19 7" />
              </svg>
            </div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">Đặt sân thành công!</h1>
            <p className="mt-1.5 max-w-xs text-sm leading-relaxed text-slate-700">
              Chủ sân đã nhận thông tin. Vui lòng đến sân trước 10 phút để khởi động.
            </p>
          </section>
        )}

        {/* Cancelled Feedback Banner */}
        {justCancelled && isCancelled && (
          <section
            role="status"
            className="rounded-xl border border-slate-300 bg-slate-100 px-4 py-3 text-center text-sm font-semibold text-slate-700"
          >
            Đã hủy lượt đặt thành công. Khung giờ đã được mở lại cho các đội khác.
          </section>
        )}

        {/* Page Title when not showing A4 banner */}
        {!(justBooked && booking.status === 'CONFIRMED') && (
          <div className="flex items-start justify-between gap-3">
            <div className="min-w-0">
              <h1 className="text-xl font-bold tracking-tight text-slate-900">Chi tiết lượt đặt sân</h1>
              <p className="mt-0.5 truncate text-sm font-medium text-slate-600">{booking.venue.name}</p>
            </div>
            <StatusBadge status={booking.status} />
          </div>
        )}

        {/* Booking Summary Card */}
        <section className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <div className="flex items-start justify-between gap-3 border-b border-slate-100 pb-3.5">
            <div className="min-w-0">
              <span className="block text-xs font-medium text-slate-500">Cụm sân</span>
              <h2 className="mt-0.5 text-base font-bold text-slate-900">{booking.venue.name}</h2>
              {booking.venue.address && (
                <p className="mt-1 text-xs leading-relaxed text-slate-600">{booking.venue.address}</p>
              )}
            </div>
            {booking.venue.phone && (
              <a
                href={`tel:${booking.venue.phone}`}
                className="inline-flex min-h-[44px] shrink-0 items-center gap-1.5 rounded-lg border border-turf-200 bg-turf-50 px-3 text-xs font-semibold text-turf-800 transition hover:bg-turf-100 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
              >
                <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                  <path
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    d="M22 16.92v3a2 2 0 01-2.18 2 19.79 19.79 0 01-8.63-3.07 19.5 19.5 0 01-6-6 19.79 19.79 0 01-3.07-8.67A2 2 0 014.11 2h3a2 2 0 012 1.72c.127.96.362 1.903.7 2.81a2 2 0 01-.45 2.11L8.09 9.91a16 16 0 006 6l1.27-1.27a2 2 0 012.11-.45c.907.338 1.85.573 2.81.7A2 2 0 0122 16.92z"
                  />
                </svg>
                <span className="tabular-nums">Gọi sân</span>
              </a>
            )}
          </div>

          <dl className="divide-y divide-slate-100 text-sm">
            {justBooked && booking.status === 'CONFIRMED' && (
              <div className="flex items-center justify-between gap-2 py-3">
                <dt className="text-slate-500">Trạng thái</dt>
                <dd>
                  <StatusBadge status={booking.status} />
                </dd>
              </div>
            )}
            <div className="flex items-center justify-between gap-2 py-3">
              <dt className="text-slate-500">Sân</dt>
              <dd className="text-right font-semibold text-slate-900">
                {booking.pitch.name} · {formatPitchType(booking.pitch.type)}
              </dd>
            </div>
            <div className="flex items-center justify-between gap-2 py-3">
              <dt className="text-slate-500">Ngày đá</dt>
              <dd className={`text-right font-semibold tabular-nums ${isCancelled ? 'text-slate-500 line-through' : 'text-slate-900'}`}>
                {dateLabel}
              </dd>
            </div>
            <div className="flex items-center justify-between gap-2 py-3">
              <dt className="text-slate-500">Khung giờ</dt>
              <dd className={`text-right font-semibold tabular-nums ${isCancelled ? 'text-slate-500 line-through' : 'text-slate-900'}`}>
                {booking.startTime} – {booking.endTime} ({booking.durationMin} phút)
              </dd>
            </div>
            <div className="flex items-center justify-between gap-2 py-3">
              <dt className="text-slate-500">Khách đặt</dt>
              <dd className="text-right font-semibold text-slate-900">
                {booking.customerName}
                {booking.teamName ? <span className="font-normal text-slate-600"> · {booking.teamName}</span> : null}
              </dd>
            </div>
            <div className="flex items-center justify-between gap-2 pt-3.5 pb-1">
              <div>
                <dt className="font-medium text-slate-700">Tổng tiền</dt>
                <span className="text-xs text-slate-500">Thanh toán tại sân</span>
              </div>
              <dd className={`text-xl font-bold tabular-nums ${isCancelled ? 'text-slate-500 line-through' : 'text-turf-700'}`}>
                {formatVnd(booking.price)}
              </dd>
            </div>
          </dl>
        </section>

        {/* Save Link Block */}
        <section className="rounded-xl border border-slate-200 bg-slate-100/70 p-4 space-y-3">
          <div className="flex items-center gap-2">
            <svg className="h-5 w-5 shrink-0 text-turf-700" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              <path strokeLinecap="round" strokeLinejoin="round" d="M10 13a5 5 0 007.54.54l3-3a5 5 0 00-7.07-7.07l-1.72 1.71" />
              <path strokeLinecap="round" strokeLinejoin="round" d="M14 11a5 5 0 00-7.54-.54l-3 3a5 5 0 007.07 7.07l1.71-1.71" />
            </svg>
            <h2 className="text-sm font-bold text-slate-900">Lưu lại đường link này</h2>
          </div>
          <p className="text-xs leading-relaxed text-slate-600">
            Hệ thống không yêu cầu tài khoản. Đường link này là cách <strong>DUY NHẤT</strong> để bạn xem lại thông tin hoặc hủy lượt đặt sân.
          </p>
          <div className="flex items-center gap-2 rounded-lg border border-slate-300 bg-white py-1 pr-1.5 pl-3">
            <span className="flex-1 truncate font-mono text-xs text-slate-700 select-all">
              {window.location.href}
            </span>
            <button
              type="button"
              onClick={handleCopyLink}
              className={`min-h-[44px] shrink-0 rounded-md px-3.5 text-xs font-semibold transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                copied
                  ? 'bg-turf-100 text-turf-800'
                  : 'bg-turf-700 text-white hover:bg-turf-800'
              }`}
            >
              {copied ? 'Đã sao chép' : 'Sao chép link'}
            </button>
          </div>
        </section>

        {/* Cancel Error Inline */}
        {cancelError && (
          <div
            role="alert"
            className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800 space-y-2.5"
          >
            <p className="font-semibold">{cancelError.message}</p>
            {callPhone && (
              <a
                href={`tel:${callPhone}`}
                className="inline-flex min-h-[44px] w-full items-center justify-center rounded-lg bg-turf-700 px-4 text-sm font-semibold text-white transition hover:bg-turf-800"
              >
                Gọi chủ sân · {formattedCallPhone}
              </a>
            )}
          </div>
        )}

        {/* Cancellation Action / Blocked Reason */}
        {booking.canCancel ? (
          <section className="space-y-3">
            <div className="flex items-start gap-2 rounded-xl border border-peak-500/35 bg-peak-100/70 px-3.5 py-2.5 text-xs leading-relaxed text-peak-800">
              <svg className="mt-0.5 h-4 w-4 shrink-0 text-peak-600" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <circle cx="12" cy="12" r="9" />
                <path strokeLinecap="round" d="M12 7v5l3 2" />
              </svg>
              <span className="tabular-nums">
                Hủy miễn phí đến <strong>{deadlineLabel}</strong>.
              </span>
            </div>
            <button
              type="button"
              disabled={isActionCoolingDown}
              onClick={() => {
                setCancelError(null);
                setConfirmOpen(true);
              }}
              className="flex min-h-[48px] w-full items-center justify-center gap-2 rounded-lg border border-red-300 bg-red-50 px-4 text-sm font-bold text-red-700 transition hover:bg-red-100 focus-visible:ring-2 focus-visible:ring-red-600 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-60"
            >
              <svg className="h-5 w-5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <circle cx="12" cy="12" r="9" />
                <path strokeLinecap="round" d="M15 9l-6 6M9 9l6 6" />
              </svg>
              <span>
                {isActionCoolingDown ? `Hủy lượt đặt (${actionCooldownSec}s)` : 'Hủy lượt đặt'}
              </span>
            </button>
          </section>
        ) : (
          <section className="space-y-3">
            {booking.cancelBlockedReason === 'DEADLINE_PASSED' ? (
              <div className="rounded-xl border border-peak-500/45 bg-peak-100/80 p-4 space-y-3">
                <div className="flex items-start gap-2.5">
                  <svg className="mt-0.5 h-5 w-5 shrink-0 text-peak-600" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                    <circle cx="12" cy="12" r="9" />
                    <path strokeLinecap="round" d="M12 7v5l3 2" />
                  </svg>
                  <div>
                    <h3 className="text-sm font-bold text-peak-800">Đã quá hạn hủy trực tuyến</h3>
                    <p className="mt-1 text-xs leading-relaxed text-slate-700 tabular-nums">
                      Lượt đặt chỉ hỗ trợ tự hủy đến <strong>{deadlineLabel}</strong>. Vui lòng gọi trực tiếp chủ sân để được hỗ trợ.
                    </p>
                  </div>
                </div>
                {booking.venue.phone && (
                  <a
                    href={`tel:${booking.venue.phone}`}
                    className="flex min-h-[48px] w-full items-center justify-center gap-2 rounded-lg bg-turf-700 px-4 text-sm font-bold text-white transition hover:bg-turf-800 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
                  >
                    <span className="tabular-nums">Gọi chủ sân · {formattedVenuePhone}</span>
                  </a>
                )}
              </div>
            ) : booking.cancelBlockedReason === 'ALREADY_CANCELLED' ? (
              <div className="rounded-xl border border-slate-200 bg-slate-100 p-4 text-center space-y-2.5">
                <p className="text-sm font-semibold text-slate-700">Lượt đặt này đã được hủy</p>
                <Link
                  to={`/v/${booking.venue.slug}`}
                  className="inline-flex min-h-[44px] items-center justify-center rounded-lg bg-turf-700 px-4 text-sm font-semibold text-white transition hover:bg-turf-800"
                >
                  Đặt khung giờ khác
                </Link>
              </div>
            ) : (
              <div className="rounded-xl border border-slate-200 bg-slate-100 p-4 text-center space-y-2.5">
                <p className="text-sm font-semibold text-slate-700">Lượt đặt này không thể hủy trực tuyến</p>
                {booking.venue.phone && (
                  <a
                    href={`tel:${booking.venue.phone}`}
                    className="inline-flex min-h-[44px] items-center justify-center rounded-lg border border-slate-300 bg-white px-4 text-sm font-semibold text-slate-800 transition hover:bg-slate-50"
                  >
                    <span className="tabular-nums">Liên hệ sân · {formattedVenuePhone}</span>
                  </a>
                )}
              </div>
            )}

            <Button type="button" variant="secondary" fullWidth disabled className="min-h-[44px]">
              Hủy lượt đặt
            </Button>
          </section>
        )}

        <footer className="pt-2 text-center">
          <Link
            to={`/v/${booking.venue.slug}`}
            className="inline-flex min-h-[44px] items-center justify-center px-3 text-sm font-semibold text-turf-700 hover:text-turf-800 hover:underline"
          >
            Quay về trang đặt sân {booking.venue.name}
          </Link>
        </footer>
      </main>

      <ConfirmModal
        open={confirmOpen}
        danger
        title="Xác nhận hủy lượt đặt?"
        description={
          <span>
            Bạn chắc chắn muốn hủy khung giờ{' '}
            <strong className="text-slate-900 tabular-nums">
              {booking.startTime} – {booking.endTime}
            </strong>{' '}
            ({dateLabel}) tại <strong className="text-slate-900">{booking.pitch.name}</strong>? Thao tác này không thể hoàn tác.
          </span>
        }
        confirmLabel="Xác nhận hủy"
        cancelLabel="Giữ lại lịch"
        loading={cancelMutation.isPending}
        onConfirm={handleConfirmCancel}
        onClose={() => setConfirmOpen(false)}
      />
    </div>
  );
}
