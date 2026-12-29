import { useEffect, useRef, useState } from 'react';
import { parseApiError } from '../api/client';
import { useMarkBookingSeen, useUpdateBookingStatus } from '../hooks/useOwnerData';
import type { BookingSource, BookingStatus, OwnerBookingDto } from '../types/api';
import { formatBookingSource, formatPitchType, formatVnd } from '../utils/format';
import { formatPhoneDisplay } from '../utils/phone';
import { getVnDateParts } from '../utils/vietnamTime';
import { StatusBadge } from './StatusBadge';
import { Button } from './ui/Button';
import { ConfirmModal } from './ui/ConfirmModal';
import { useToast } from './ui/Toast';

interface BookingDetailDrawerProps {
  booking: OwnerBookingDto | null;
  venueId: number;
  venueSlug: string;
  date: string;
  onClose: () => void;
  onUpdated: (updated: OwnerBookingDto) => void;
}

const SOURCE_BADGE_STYLE: Record<BookingSource, string> = {
  ONLINE: 'border-blue-200 bg-blue-50 text-blue-700',
  PHONE: 'border-turf-200 bg-turf-50 text-turf-700',
  AI: 'border-amber-200 bg-peak-100 text-peak-800',
};

export function BookingDetailDrawer({
  booking,
  venueId,
  venueSlug,
  date,
  onClose,
  onUpdated,
}: BookingDetailDrawerProps) {
  const { showToast } = useToast();
  const updateStatusMutation = useUpdateBookingStatus(venueId, date, venueSlug);
  const markSeenMutation = useMarkBookingSeen(venueId, date);

  const [actionError, setActionError] = useState<string | null>(null);
  const [confirmCancelOpen, setConfirmCancelOpen] = useState(false);
  const [nowMs, setNowMs] = useState(() => Date.now());

  const closeBtnRef = useRef<HTMLButtonElement | null>(null);
  const markedIdRef = useRef<number | null>(null);

  const isPending = updateStatusMutation.isPending;

  // Reset UI state and mark unseen booking as seen when drawer opens
  useEffect(() => {
    if (!booking) {
      markedIdRef.current = null;
      setActionError(null);
      setConfirmCancelOpen(false);
      return;
    }

    setActionError(null);
    setConfirmCancelOpen(false);
    setNowMs(Date.now());

    const isSeen = booking.seen ?? booking.seenByOwner;
    if (!isSeen && markedIdRef.current !== booking.id) {
      markedIdRef.current = booking.id;
      markSeenMutation.mutate(booking.id);
    }
  }, [booking?.id]); // eslint-disable-line react-hooks/exhaustive-deps

  // Keep live "before start" check updated while drawer stays open
  useEffect(() => {
    if (!booking) return;
    const timer = window.setInterval(() => setNowMs(Date.now()), 15_000);
    return () => window.clearInterval(timer);
  }, [booking?.id]);

  // Body scroll lock, focus close button, Esc closes drawer (unless ConfirmModal is open)
  useEffect(() => {
    if (!booking) return;
    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';

    const focusTimer = window.setTimeout(() => {
      closeBtnRef.current?.focus();
    }, 30);

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !confirmCancelOpen && !isPending) {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.clearTimeout(focusTimer);
      document.body.style.overflow = prevOverflow;
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [booking, confirmCancelOpen, isPending, onClose]);

  if (!booking) return null;

  const isSeen = booking.seen ?? booking.seenByOwner;
  const startParts = getVnDateParts(booking.startAt);
  const createdParts = getVnDateParts(booking.createdAt);
  const durationMin = Math.max(
    0,
    Math.round((Date.parse(booking.endAt) - Date.parse(booking.startAt)) / 60_000),
  );
  const startTimeLabel = booking.startTime || `${startParts.hour}:${startParts.minute}`;
  const endParts = getVnDateParts(booking.endAt);
  const endTimeLabel =
    booking.endTime ||
    (endParts.dateKey > startParts.dateKey && `${endParts.hour}:${endParts.minute}` === '00:00'
      ? '24:00'
      : `${endParts.hour}:${endParts.minute}`);

  const isBeforeStart = nowMs < Date.parse(booking.startAt);
  const formattedPhone = formatPhoneDisplay(booking.phone);

  const handleStatusChange = async (targetStatus: BookingStatus, successMessage: string) => {
    setActionError(null);
    try {
      const updated = await updateStatusMutation.mutateAsync({
        bookingId: booking.id,
        status: targetStatus,
      });
      setConfirmCancelOpen(false);
      onUpdated(updated);
      showToast(successMessage, 'success');
    } catch (error) {
      const parsed = parseApiError(error);
      setActionError(parsed.message);
      setConfirmCancelOpen(false);
    }
  };

  return (
    <>
      <div
        className="fixed inset-0 z-50 flex items-end justify-end bg-slate-900/45 backdrop-blur-[1px] sm:items-stretch"
        onClick={(e) => {
          if (e.target === e.currentTarget && !isPending && !confirmCancelOpen) {
            onClose();
          }
        }}
      >
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="booking-drawer-title"
          className="flex max-h-[92vh] w-full flex-col rounded-t-2xl bg-white shadow-xl sm:h-full sm:max-h-none sm:max-w-[440px] sm:rounded-none sm:rounded-l-2xl"
        >
          {/* Mobile drag handle */}
          <div className="flex justify-center pt-2.5 sm:hidden" aria-hidden="true">
            <div className="h-1.5 w-10 rounded-full bg-slate-300" />
          </div>

          {/* Header */}
          <div className="flex items-start justify-between gap-3 border-b border-slate-200 px-5 py-4">
            <div className="min-w-0 space-y-2">
              <h2 id="booking-drawer-title" className="text-lg font-bold text-slate-900">
                Chi tiết lượt đặt
              </h2>
              <div className="flex flex-wrap items-center gap-2">
                <StatusBadge status={booking.status} />
                {!isSeen && (
                  <span className="inline-flex items-center gap-1.5 rounded-full border border-peak-500/40 bg-peak-100 px-2.5 py-0.5 text-xs font-semibold text-peak-800">
                    <span aria-hidden="true" className="h-2 w-2 rounded-full bg-peak-500" />
                    Mới chưa xem
                  </span>
                )}
              </div>
            </div>
            <button
              ref={closeBtnRef}
              type="button"
              onClick={onClose}
              disabled={isPending}
              aria-label="Đóng chi tiết lượt đặt"
              className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-slate-500 transition hover:bg-slate-100 hover:text-slate-900 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none disabled:opacity-50"
            >
              <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
              </svg>
            </button>
          </div>

          {/* Scrollable Body */}
          <div className="flex-1 space-y-5 overflow-y-auto px-5 py-5">
            {/* Summary Card */}
            <div className="space-y-2.5 rounded-xl border border-turf-200 bg-turf-50 p-4">
              <p className="text-sm font-bold text-slate-900">
                {booking.pitchName} · {formatPitchType(booking.pitchType)}
              </p>
              <div className="space-y-1.5 text-sm text-slate-700">
                <div className="flex items-center gap-2">
                  <svg className="h-4 w-4 shrink-0 text-turf-700" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                    <rect x="3" y="4" width="18" height="18" rx="2" />
                    <path strokeLinecap="round" d="M16 2v4M8 2v4M3 10h18" />
                  </svg>
                  <span>
                    {startParts.weekdayLabel}, {startParts.day}/{startParts.month}/{startParts.year}
                  </span>
                </div>
                <div className="flex items-center gap-2 tabular-nums">
                  <svg className="h-4 w-4 shrink-0 text-turf-700" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                    <circle cx="12" cy="12" r="9" />
                    <path strokeLinecap="round" strokeLinejoin="round" d="M12 7v5l3 2" />
                  </svg>
                  <span>
                    {startTimeLabel} – {endTimeLabel} ({durationMin} phút)
                  </span>
                </div>
              </div>
              <div className="flex items-center justify-between border-t border-turf-200/80 pt-3">
                <span className="text-xs font-medium text-slate-600">Tổng tiền</span>
                <span className="text-xl font-bold text-turf-700 tabular-nums">
                  {formatVnd(booking.price)}
                </span>
              </div>
            </div>

            {actionError && (
              <div
                role="alert"
                className="rounded-xl border border-red-200 bg-red-50 px-3.5 py-3 text-sm font-medium text-red-800"
              >
                {actionError}
              </div>
            )}

            {/* Customer Details */}
            <section className="space-y-3" aria-label="Thông tin khách đặt">
              <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500">
                Thông tin khách đặt
              </h3>
              <dl className="divide-y divide-slate-100 rounded-xl border border-slate-200 bg-white">
                <div className="flex items-center justify-between gap-3 px-4 py-3">
                  <dt className="text-sm text-slate-500">Khách hàng</dt>
                  <dd className="text-right text-sm font-semibold text-slate-900">
                    {booking.customerName}
                  </dd>
                </div>
                <div className="flex items-center justify-between gap-3 px-4 py-3">
                  <dt className="text-sm text-slate-500">Số điện thoại</dt>
                  <dd className="flex items-center gap-2">
                    <span className="text-sm font-semibold text-slate-900 tabular-nums">
                      {formattedPhone}
                    </span>
                    <a
                      href={`tel:${booking.phone}`}
                      aria-label={`Gọi điện cho ${booking.customerName}`}
                      className="inline-flex min-h-[44px] items-center gap-1.5 rounded-lg border border-turf-200 bg-turf-100 px-3 py-2 text-xs font-semibold text-turf-800 transition hover:bg-turf-200 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
                    >
                      <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                        <path
                          strokeLinecap="round"
                          strokeLinejoin="round"
                          d="M22 16.92v3a2 2 0 01-2.18 2 19.79 19.79 0 01-8.63-3.07 19.5 19.5 0 01-6-6 19.79 19.79 0 01-3.07-8.67A2 2 0 014.11 2h3a2 2 0 012 1.72 12.84 12.84 0 00.7 2.81 2 2 0 01-.45 2.11L8.09 9.91a16 16 0 006 6l1.27-1.27a2 2 0 012.11-.45 12.84 12.84 0 002.81.7A2 2 0 0122 16.92z"
                        />
                      </svg>
                      <span>Gọi điện</span>
                    </a>
                  </dd>
                </div>
                <div className="flex items-center justify-between gap-3 px-4 py-3">
                  <dt className="text-sm text-slate-500">Tên đội</dt>
                  <dd className="text-right text-sm font-medium text-slate-900">
                    {booking.teamName || 'Không có'}
                  </dd>
                </div>
                <div className="flex items-center justify-between gap-3 px-4 py-3">
                  <dt className="text-sm text-slate-500">Nguồn đặt</dt>
                  <dd>
                    <span
                      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${SOURCE_BADGE_STYLE[booking.source]}`}
                    >
                      {formatBookingSource(booking.source)}
                    </span>
                  </dd>
                </div>
                <div className="flex items-center justify-between gap-3 px-4 py-3">
                  <dt className="text-sm text-slate-500">Thời điểm đặt</dt>
                  <dd className="text-right text-xs font-medium text-slate-600 tabular-nums">
                    {createdParts.hour}:{createdParts.minute} · {createdParts.weekdayLabel},{' '}
                    {createdParts.day}/{createdParts.month}/{createdParts.year}
                  </dd>
                </div>
              </dl>
            </section>
          </div>

          {/* Sticky Footer Actions */}
          <div className="border-t border-slate-200 bg-white px-5 py-4 pb-[max(1rem,env(safe-area-inset-bottom))] sm:rounded-bl-2xl">
            <h3 className="mb-3 text-xs font-bold uppercase tracking-wider text-slate-500">
              Cập nhật trạng thái lượt đặt
            </h3>

            {booking.status === 'CONFIRMED' && (
              <div className="space-y-2.5">
                {isBeforeStart && (
                  <p className="rounded-lg bg-slate-100 px-3 py-2 text-xs text-slate-600">
                    Nút <strong className="font-semibold text-slate-800">Đã đá</strong> và{' '}
                    <strong className="font-semibold text-slate-800">Bùng sân</strong> sẽ mở từ giờ
                    bắt đầu ({startTimeLabel}).
                  </p>
                )}
                <div className="grid grid-cols-2 gap-2.5">
                  <Button
                    type="button"
                    variant="secondary"
                    disabled={isBeforeStart || isPending}
                    loading={isPending && updateStatusMutation.variables?.status === 'COMPLETED'}
                    title={isBeforeStart ? `Chưa đến giờ đá (bắt đầu lúc ${startTimeLabel})` : undefined}
                    onClick={() => handleStatusChange('COMPLETED', 'Đã đánh dấu lượt đặt là Đã đá')}
                    className="border-slate-300 bg-slate-50 text-slate-800 hover:bg-slate-200"
                  >
                    Đã đá
                  </Button>
                  <Button
                    type="button"
                    variant="secondary"
                    disabled={isBeforeStart || isPending}
                    loading={isPending && updateStatusMutation.variables?.status === 'NO_SHOW'}
                    title={isBeforeStart ? `Chưa đến giờ đá (bắt đầu lúc ${startTimeLabel})` : undefined}
                    onClick={() => handleStatusChange('NO_SHOW', 'Đã đánh dấu lượt đặt là Bùng sân')}
                    className="border-red-300 bg-red-50 text-red-800 hover:bg-red-100"
                  >
                    Bùng sân
                  </Button>
                </div>
                <button
                  type="button"
                  disabled={isPending}
                  onClick={() => setConfirmCancelOpen(true)}
                  className="inline-flex min-h-[44px] w-full items-center justify-center rounded-lg border border-red-300 bg-white px-4 py-2.5 text-sm font-semibold text-red-600 transition hover:bg-red-50 focus-visible:ring-2 focus-visible:ring-red-600 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-60"
                >
                  Hủy lượt đặt
                </button>
              </div>
            )}

            {(booking.status === 'COMPLETED' || booking.status === 'NO_SHOW') && (
              <div className="space-y-2.5">
                <Button
                  type="button"
                  fullWidth
                  disabled={isPending}
                  loading={isPending && updateStatusMutation.variables?.status === 'CONFIRMED'}
                  onClick={() =>
                    handleStatusChange('CONFIRMED', 'Đã đặt lại trạng thái thành Đã xác nhận')
                  }
                >
                  Đặt lại là đã xác nhận
                </Button>
                <Button
                  type="button"
                  variant="secondary"
                  fullWidth
                  disabled={isPending}
                  loading={
                    isPending &&
                    updateStatusMutation.variables?.status ===
                      (booking.status === 'COMPLETED' ? 'NO_SHOW' : 'COMPLETED')
                  }
                  onClick={() =>
                    booking.status === 'COMPLETED'
                      ? handleStatusChange('NO_SHOW', 'Đã chuyển sang Bùng sân')
                      : handleStatusChange('COMPLETED', 'Đã chuyển sang Đã đá')
                  }
                >
                  {booking.status === 'COMPLETED' ? 'Chuyển sang Bùng sân' : 'Chuyển sang Đã đá'}
                </Button>
              </div>
            )}

            {booking.status === 'CANCELLED' && (
              <p className="rounded-xl border border-slate-200 bg-slate-100 px-3.5 py-3 text-xs leading-relaxed text-slate-600">
                Lượt đặt đã hủy và chỉ ở chế độ xem. Nếu khách muốn đặt lại, vui lòng tạo lịch mới.
              </p>
            )}
          </div>
        </div>
      </div>

      <ConfirmModal
        open={confirmCancelOpen}
        title="Xác nhận hủy lượt đặt?"
        description={
          <p>
            Lượt đặt của <strong>{booking.customerName}</strong> ({booking.pitchName},{' '}
            <span className="tabular-nums">
              {startTimeLabel} – {endTimeLabel}
            </span>
            ) sẽ chuyển sang trạng thái <strong>Đã hủy</strong> và{' '}
            <strong>khung giờ này sẽ được mở lại</strong> để khách khác có thể đặt. Thao tác này
            không thể hoàn tác.
          </p>
        }
        confirmLabel="Hủy lượt đặt"
        cancelLabel="Quay lại"
        danger
        loading={isPending && updateStatusMutation.variables?.status === 'CANCELLED'}
        onConfirm={() =>
          handleStatusChange('CANCELLED', 'Đã hủy lượt đặt và mở lại khung giờ')
        }
        onClose={() => setConfirmCancelOpen(false)}
      />
    </>
  );
}
