import { useEffect, useRef, useState } from 'react';
import type { CreateManualBookingResponse } from '../types/api';
import { formatVnd } from '../utils/format';
import { formatVnWeekdayDate } from '../utils/vietnamTime';
import { Button } from './ui/Button';

interface ManualBookingLinkModalProps {
  booking: CreateManualBookingResponse | null;
  bookingDate: string;
  onClose: () => void;
}

export function ManualBookingLinkModal({
  booking,
  bookingDate,
  onClose,
}: ManualBookingLinkModalProps) {
  const [copied, setCopied] = useState(false);
  const copyBtnRef = useRef<HTMLButtonElement | null>(null);

  useEffect(() => {
    if (!booking) {
      setCopied(false);
      return;
    }
    setCopied(false);
    const focusTimer = window.setTimeout(() => copyBtnRef.current?.focus(), 40);

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.clearTimeout(focusTimer);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [booking, onClose]);

  if (!booking) return null;

  const relativePath = `/bookings/${booking.cancelToken}`;
  const shareUrl = `${window.location.origin}${relativePath}`;

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(shareUrl);
      setCopied(true);
    } catch {
      const textarea = document.createElement('textarea');
      textarea.value = shareUrl;
      textarea.style.position = 'fixed';
      textarea.style.opacity = '0';
      document.body.appendChild(textarea);
      textarea.select();
      try {
        document.execCommand('copy');
        setCopied(true);
      } finally {
        document.body.removeChild(textarea);
      }
    }
    window.setTimeout(() => setCopied(false), 3000);
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/45 p-4"
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          onClose();
        }
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="manual-link-modal-title"
        className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-xl"
      >
        <div className="flex items-start gap-3">
          <span className="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-turf-100 text-turf-700">
            <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
              <circle cx="12" cy="12" r="9" />
              <path strokeLinecap="round" strokeLinejoin="round" d="M8.5 12.5l2.5 2.5 4.5-5" />
            </svg>
          </span>
          <div>
            <h3 id="manual-link-modal-title" className="text-lg font-bold text-slate-900">
              Đã tạo lịch thành công
            </h3>
            <p className="mt-1 text-sm text-slate-600">
              Sao chép link bên dưới để gửi cho khách qua Zalo xem chi tiết hoặc tự hủy lịch.
            </p>
          </div>
        </div>

        <div className="mt-4 space-y-1.5 rounded-xl border border-turf-200 bg-turf-50 p-3.5 text-sm">
          <p className="font-bold text-slate-900">{booking.pitchName}</p>
          <p className="text-slate-700 tabular-nums">
            {formatVnWeekdayDate(bookingDate)} · {booking.startTime} – {booking.endTime}
          </p>
          <p className="font-bold text-turf-700 tabular-nums">{formatVnd(booking.price)}</p>
        </div>

        <div className="mt-4">
          <label htmlFor="manual-booking-share-url" className="block text-xs font-semibold text-slate-600">
            Link đặt sân cho khách
          </label>
          <input
            id="manual-booking-share-url"
            type="text"
            readOnly
            value={shareUrl}
            onFocus={(e) => e.currentTarget.select()}
            className="mt-1.5 min-h-[44px] w-full rounded-lg border border-slate-300 bg-slate-100 px-3 py-2 text-xs text-slate-800 select-all focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none"
          />
          <span className="sr-only" aria-live="polite">
            {copied ? 'Đã sao chép link đặt sân vào bộ nhớ tạm' : ''}
          </span>
        </div>

        <div className="mt-5 flex flex-col gap-2.5">
          <button
            ref={copyBtnRef}
            type="button"
            onClick={handleCopy}
            className="inline-flex min-h-[44px] w-full items-center justify-center gap-2 rounded-lg bg-turf-700 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-turf-800 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:ring-offset-2 focus-visible:outline-none"
          >
            {copied ? 'Đã sao chép link!' : 'Sao chép link cho khách'}
          </button>
          <div className="grid grid-cols-2 gap-2.5">
            <a
              href={relativePath}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex min-h-[44px] items-center justify-center rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
            >
              Mở link xem thử
            </a>
            <Button type="button" variant="secondary" fullWidth onClick={onClose}>
              Đóng
            </Button>
          </div>
        </div>
      </div>
    </div>
  );
}
