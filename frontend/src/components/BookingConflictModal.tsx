import { useEffect } from 'react';
import type { AvailableSlot, PitchType } from '../types/api';
import { formatVnd } from '../utils/format';
import { formatVnWeekdayDate } from '../utils/vietnamTime';
import { Button } from './ui/Button';

export interface ConflictFailedSlot {
  pitchId: number;
  pitchName: string;
  pitchType: PitchType;
  date: string;
  durationMin: number;
  startTime: string;
  endTime: string;
}

export interface SuggestedSlotOption {
  pitchId: number;
  pitchName: string;
  pitchType: PitchType;
  slot: AvailableSlot;
  isPeak: boolean;
}

interface BookingConflictModalProps {
  open: boolean;
  message: string;
  failedSlot: ConflictFailedSlot | null;
  suggestedSlots: SuggestedSlotOption[];
  isRefreshing: boolean;
  onPickAlternative: (option: SuggestedSlotOption) => void;
  onClose: () => void;
}

export function BookingConflictModal({
  open,
  message,
  failedSlot,
  suggestedSlots,
  isRefreshing,
  onPickAlternative,
  onClose,
}: BookingConflictModalProps) {
  useEffect(() => {
    if (!open) return;
    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      document.body.style.overflow = prevOverflow;
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [open, onClose]);

  if (!open || !failedSlot) {
    return null;
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/45 p-4 backdrop-blur-[1px]"
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          onClose();
        }
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="booking-conflict-title"
        className="flex w-full max-w-sm flex-col items-center rounded-2xl bg-white p-6 text-center shadow-xl"
      >
        <div className="mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-red-100 text-red-600">
          <svg className="h-7 w-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
            <rect x="3" y="4" width="18" height="18" rx="2" />
            <path strokeLinecap="round" d="M16 2v4M8 2v4M3 10h18M10 14l4 4m0-4l-4 4" />
          </svg>
        </div>

        <h2 id="booking-conflict-title" className="text-lg font-bold leading-snug text-slate-900">
          {message}
        </h2>

        <p className="mt-2 text-sm leading-relaxed text-slate-600">
          Khung giờ{' '}
          <span className="font-semibold text-slate-900 tabular-nums">
            {failedSlot.startTime} – {failedSlot.endTime}
          </span>{' '}
          tại <span className="font-semibold text-slate-900">{failedSlot.pitchName}</span> (
          {formatVnWeekdayDate(failedSlot.date)}) không thể đặt lúc này. Danh sách giờ trống đã được làm mới.
        </p>

        {(isRefreshing || suggestedSlots.length > 0) && (
          <div className="mt-5 w-full rounded-xl border border-slate-200 bg-slate-50 p-3 text-left">
            <p className="mb-2.5 text-xs font-semibold text-slate-700">
              Khung giờ trống gần nhất cùng ngày:
            </p>
            {isRefreshing ? (
              <div className="space-y-2" aria-busy="true">
                <div className="h-11 animate-pulse rounded-lg bg-slate-200/80" />
                <div className="h-11 animate-pulse rounded-lg bg-slate-200/80" />
              </div>
            ) : (
              <div className="space-y-2">
                {suggestedSlots.map((option) => (
                  <button
                    key={`${option.pitchId}-${option.slot.startAt}`}
                    type="button"
                    onClick={() => onPickAlternative(option)}
                    className="flex min-h-[44px] w-full items-center justify-between gap-2 rounded-lg border border-slate-200 bg-white px-3 py-2 text-left transition hover:border-turf-600 hover:bg-turf-50 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
                  >
                    <div className="min-w-0">
                      <p className="text-sm font-semibold text-slate-900 tabular-nums">
                        {option.slot.startTime} – {option.slot.endTime}
                      </p>
                      <p className="truncate text-xs text-slate-500">{option.pitchName}</p>
                    </div>
                    <div className="flex shrink-0 items-center gap-1.5">
                      {option.isPeak && (
                        <span className="rounded-full bg-peak-100 px-2 py-0.5 text-[11px] font-semibold text-peak-800">
                          Cao điểm
                        </span>
                      )}
                      <span className="text-sm font-bold text-turf-700 tabular-nums">
                        {formatVnd(option.slot.price)}
                      </span>
                    </div>
                  </button>
                ))}
              </div>
            )}
          </div>
        )}

        <div className="mt-5 w-full">
          <Button type="button" fullWidth onClick={onClose} className="min-h-[44px]">
            Chọn khung giờ khác
          </Button>
        </div>
      </div>
    </div>
  );
}
