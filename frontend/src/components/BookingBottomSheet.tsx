import { useEffect, useState } from 'react';
import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { parseApiError } from '../api/client';
import { useCreatePublicBooking } from '../hooks/usePublicVenue';
import { useRetryCooldown } from '../hooks/useRetryCooldown';
import {
  publicBookingSchema,
  type PublicBookingFormValues,
  type PublicBookingSubmitValues,
} from '../schemas/publicBooking';
import type {
  AvailableSlot,
  CreatePublicBookingResponse,
  PitchType,
  PublicVenueResponse,
} from '../types/api';
import { formatPitchType, formatVnd } from '../utils/format';
import { formatVnWeekdayDate } from '../utils/vietnamTime';
import { Button } from './ui/Button';
import { Input } from './ui/Input';

export interface SelectedBookingSlot {
  pitchId: number;
  pitchName: string;
  pitchType: PitchType;
  date: string;
  durationMin: number;
  slot: AvailableSlot;
  isPeak: boolean;
}

interface BookingBottomSheetProps {
  open: boolean;
  venue: PublicVenueResponse;
  selectedSlot: SelectedBookingSlot | null;
  onClose: () => void;
  onSuccess: (response: CreatePublicBookingResponse) => void;
  onConflict: (message: string, failedSlot: SelectedBookingSlot) => void;
}

export function BookingBottomSheet({
  open,
  venue,
  selectedSlot,
  onClose,
  onSuccess,
  onConflict,
}: BookingBottomSheetProps) {
  const [formBannerError, setFormBannerError] = useState<string | null>(null);
  const createBookingMutation = useCreatePublicBooking(venue.slug);
  const { remainingSeconds, isCoolingDown, startCooldown, clearCooldown } = useRetryCooldown();

  const form = useForm<PublicBookingFormValues, unknown, PublicBookingSubmitValues>({
    resolver: zodResolver(publicBookingSchema),
    defaultValues: {
      customerName: '',
      phone: '',
      teamName: '',
    },
  });

  const isSubmitting = createBookingMutation.isPending;

  useEffect(() => {
    if (!open) {
      setFormBannerError(null);
      return;
    }
    setFormBannerError(null);
    clearCooldown();
    form.clearErrors();
    const timer = window.setTimeout(() => {
      form.setFocus('customerName');
    }, 60);
    return () => window.clearTimeout(timer);
  }, [open, selectedSlot?.pitchId, selectedSlot?.slot.startAt, form]);

  useEffect(() => {
    if (!open) return;
    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !isSubmitting) {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      document.body.style.overflow = prevOverflow;
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [open, isSubmitting, onClose]);

  if (!open || !selectedSlot) {
    return null;
  }

  const handleSubmit = form.handleSubmit(async (values) => {
    setFormBannerError(null);
    try {
      const response = await createBookingMutation.mutateAsync({
        pitchId: selectedSlot.pitchId,
        startAt: selectedSlot.slot.startAt,
        durationMin: selectedSlot.durationMin,
        customerName: values.customerName,
        phone: values.phone,
        teamName: values.teamName ? values.teamName : null,
      });
      form.reset({ customerName: '', phone: '', teamName: '' });
      onSuccess(response);
    } catch (error) {
      const parsed = parseApiError(error);
      if (parsed.status === 409) {
        onConflict(parsed.message, selectedSlot);
        return;
      }

      if (parsed.status === 400) {
        let hasGeneralError = false;
        for (const [field, msg] of Object.entries(parsed.fieldErrors)) {
          if (field === 'customerName' || field === 'phone' || field === 'teamName') {
            form.setError(field, { type: 'server', message: msg });
          } else {
            hasGeneralError = true;
            setFormBannerError(msg);
          }
        }
        if (!hasGeneralError && Object.keys(parsed.fieldErrors).length === 0) {
          setFormBannerError(parsed.message);
        } else if (
          hasGeneralError &&
          !parsed.fieldErrors.startAt &&
          !parsed.fieldErrors.durationMin &&
          !parsed.fieldErrors.pitchId
        ) {
          setFormBannerError(parsed.message);
        }
        return;
      }

      if (parsed.status === 429 || parsed.status === 503) {
        startCooldown(parsed.retryAfterSeconds);
        setFormBannerError(parsed.message);
        return;
      }

      setFormBannerError(parsed.message);
    }
  });

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-slate-900/45 backdrop-blur-[1px] sm:items-center sm:p-4"
      onClick={(e) => {
        if (e.target === e.currentTarget && !isSubmitting) {
          onClose();
        }
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="booking-sheet-title"
        className="flex max-h-[92vh] w-full max-w-lg flex-col rounded-t-2xl bg-white shadow-xl sm:rounded-2xl"
      >
        {/* Drag handle (mobile) */}
        <div className="flex justify-center pt-2.5 sm:hidden" aria-hidden="true">
          <div className="h-1.5 w-10 rounded-full bg-slate-300" />
        </div>

        {/* Header */}
        <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3.5">
          <h2 id="booking-sheet-title" className="text-lg font-bold text-slate-900">
            Thông tin đặt sân
          </h2>
          <button
            type="button"
            aria-label="Đóng"
            disabled={isSubmitting}
            onClick={onClose}
            className="flex h-11 w-11 items-center justify-center rounded-full text-slate-500 transition hover:bg-slate-100 hover:text-slate-900 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none disabled:opacity-50"
          >
            <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
            </svg>
          </button>
        </div>

        {/* Body */}
        <div className="flex-1 overflow-y-auto px-5 py-4 space-y-4">
          {/* Summary Card */}
          <div className="rounded-xl border border-turf-200 bg-turf-50 p-4 space-y-2.5">
            <div className="flex items-center justify-between gap-2">
              <span className="text-sm font-bold text-slate-900">
                {selectedSlot.pitchName} · {formatPitchType(selectedSlot.pitchType)}
              </span>
              {selectedSlot.isPeak && (
                <span className="inline-flex shrink-0 items-center rounded-full bg-peak-100 px-2.5 py-0.5 text-xs font-semibold text-peak-800">
                  Cao điểm
                </span>
              )}
            </div>
            <div className="flex items-center gap-1.5 text-sm text-slate-700 tabular-nums">
              <svg className="h-4 w-4 shrink-0 text-turf-700" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <rect x="3" y="4" width="18" height="18" rx="2" />
                <path strokeLinecap="round" d="M16 2v4M8 2v4M3 10h18" />
              </svg>
              <span>
                {formatVnWeekdayDate(selectedSlot.date)} · {selectedSlot.slot.startTime} – {selectedSlot.slot.endTime} ({selectedSlot.durationMin} phút)
              </span>
            </div>
            <div className="flex items-center justify-between border-t border-turf-200/80 pt-2.5">
              <span className="text-xs font-medium text-slate-600">Tổng tiền dự kiến</span>
              <span className="text-xl font-bold text-turf-700 tabular-nums">
                {formatVnd(selectedSlot.slot.price)}
              </span>
            </div>
          </div>

          {formBannerError && (
            <div
              role="alert"
              className="rounded-xl border border-red-200 bg-red-50 px-3.5 py-3 text-sm font-medium text-red-800"
            >
              {formBannerError}
            </div>
          )}

          {/* Form */}
          <form id="public-booking-form" onSubmit={handleSubmit} className="space-y-4" noValidate>
            <Input
              id="booking-customer-name"
              label="Họ và tên *"
              placeholder="Ví dụ: Nguyễn Văn An"
              autoComplete="name"
              disabled={isSubmitting}
              error={form.formState.errors.customerName?.message}
              {...form.register('customerName')}
            />
            <Input
              id="booking-phone"
              label="Số điện thoại *"
              type="tel"
              inputMode="tel"
              autoComplete="tel"
              placeholder="0901 234 567"
              disabled={isSubmitting}
              hint="Hỗ trợ định dạng 0901 234 567 hoặc +84 901 234 567"
              error={form.formState.errors.phone?.message}
              {...form.register('phone')}
            />
            <Input
              id="booking-team-name"
              label="Tên đội (tùy chọn)"
              placeholder="Ví dụ: FC Phố Cổ"
              disabled={isSubmitting}
              error={form.formState.errors.teamName?.message}
              {...form.register('teamName')}
            />
          </form>

          {/* Cancellation Policy Note */}
          <div className="flex items-start gap-2 rounded-xl border border-peak-500/30 bg-peak-100/70 px-3.5 py-2.5 text-xs leading-relaxed text-peak-800">
            <svg className="mt-0.5 h-4 w-4 shrink-0 text-peak-600" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              <circle cx="12" cy="12" r="9" />
              <path strokeLinecap="round" d="M12 8v4m0 4h.01" />
            </svg>
            <span>
              {venue.cancelBeforeHours > 0
                ? `Miễn phí hủy trước giờ đá ${venue.cancelBeforeHours} giờ bằng đường link nhận được sau khi đặt sân.`
                : 'Bạn có thể hủy trực tuyến trước giờ đá bằng đường link nhận được sau khi đặt sân.'}
            </span>
          </div>
        </div>

        {/* Sticky Footer CTA */}
        <div className="border-t border-slate-200 bg-white px-5 py-3.5 pb-[max(0.875rem,env(safe-area-inset-bottom))] sm:rounded-b-2xl">
          <Button
            type="submit"
            form="public-booking-form"
            fullWidth
            loading={isSubmitting}
            disabled={isSubmitting || isCoolingDown}
            className="min-h-[48px] text-[15px]"
          >
            {isSubmitting
              ? 'Đang xác nhận đặt sân...'
              : isCoolingDown
                ? `Thử lại sau ${remainingSeconds}s`
                : 'Xác nhận đặt sân'}
          </Button>
        </div>
      </div>
    </div>
  );
}
