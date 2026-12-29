import { zodResolver } from '@hookform/resolvers/zod';
import { useEffect, useMemo, useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link } from 'react-router-dom';
import { parseApiError } from '../api/client';
import { useCreateManualBooking, useOwnerPriceQuote } from '../hooks/useOwnerData';
import {
  manualBookingSchema,
  type ManualBookingFormValues,
  type ManualBookingSubmitValues,
} from '../schemas/manualBooking';
import type {
  CreateManualBookingResponse,
  OwnerOpeningHourItem,
  OwnerPitchResponse,
  VenueResponse,
} from '../types/api';
import { formatPitchType, formatVnd } from '../utils/format';
import {
  formatVnWeekdayDate,
  getIsoWeekdayFromDateStr,
  timeHmToMinutes,
  vnDateTimeLocalToIso,
} from '../utils/vietnamTime';
import { Button } from './ui/Button';
import { Input } from './ui/Input';

interface ManualBookingModalProps {
  open: boolean;
  venue: VenueResponse;
  pitches: OwnerPitchResponse[];
  openingHours: OwnerOpeningHourItem[];
  initialPitchId?: number;
  initialDate: string;
  initialStartTime?: string;
  onClose: () => void;
  onCreated: (response: CreateManualBookingResponse, bookingDate: string) => void;
}

const MAX_DURATION_MIN = 240;
const QUICK_DURATIONS = [60, 90, 120];

function minutesToHm(minutes: number): string {
  if (minutes >= 1440) return '24:00';
  const hh = String(Math.floor(minutes / 60)).padStart(2, '0');
  const mm = String(minutes % 60).padStart(2, '0');
  return `${hh}:${mm}`;
}

export function ManualBookingModal({
  open,
  venue,
  pitches,
  openingHours,
  initialPitchId,
  initialDate,
  initialStartTime,
  onClose,
  onCreated,
}: ManualBookingModalProps) {
  const [bannerError, setBannerError] = useState<string | null>(null);
  const createMutation = useCreateManualBooking(venue.id, venue.slug);
  const isSubmitting = createMutation.isPending;

  const activePitches = useMemo(() => pitches.filter((p) => p.active), [pitches]);
  const stepMin = venue.slotStepMin === 15 || venue.slotStepMin === 60 ? venue.slotStepMin : 30;

  const form = useForm<ManualBookingFormValues, unknown, ManualBookingSubmitValues>({
    resolver: zodResolver(manualBookingSchema),
    defaultValues: {
      pitchId: initialPitchId ?? activePitches[0]?.id ?? 0,
      date: initialDate,
      startTime: initialStartTime ?? '18:00',
      durationMin: 90 % stepMin === 0 ? 90 : 60,
      customerName: '',
      phone: '',
      teamName: '',
    },
  });

  // Reset form every time the modal opens with new initial values
  useEffect(() => {
    if (!open) {
      setBannerError(null);
      return;
    }
    setBannerError(null);
    const defaultPitchId =
      initialPitchId && activePitches.some((p) => p.id === initialPitchId)
        ? initialPitchId
        : (activePitches[0]?.id ?? 0);
    const preferredDuration = 90 % stepMin === 0 ? 90 : 60;
    form.reset({
      pitchId: defaultPitchId,
      date: initialDate,
      startTime: initialStartTime ?? '18:00',
      durationMin: preferredDuration,
      customerName: '',
      phone: '',
      teamName: '',
    });
  }, [open, initialPitchId, initialDate, initialStartTime, stepMin]); // eslint-disable-line react-hooks/exhaustive-deps

  // Body scroll lock and Esc to close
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

  const watchedPitchId = Number(form.watch('pitchId') ?? 0);
  const watchedDate = form.watch('date') ?? '';
  const watchedStartTime = form.watch('startTime') ?? '';
  const watchedDurationMin = Number(form.watch('durationMin') ?? 0);

  const selectedPitch = useMemo(
    () => activePitches.find((p) => p.id === watchedPitchId) ?? null,
    [activePitches, watchedPitchId],
  );

  const dayOpening = useMemo(() => {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(watchedDate)) return null;
    const weekday = getIsoWeekdayFromDateStr(watchedDate);
    return openingHours.find((item) => item.weekday === weekday) ?? null;
  }, [openingHours, watchedDate]);

  const isClosedDay = !dayOpening || dayOpening.closed || !dayOpening.openTime || !dayOpening.closeTime;

  const { startTimeOptions, openMin, closeMin } = useMemo(() => {
    if (isClosedDay || !dayOpening?.openTime || !dayOpening?.closeTime) {
      return { startTimeOptions: [] as string[], openMin: 0, closeMin: 0 };
    }
    const openM = timeHmToMinutes(dayOpening.openTime);
    const closeM = dayOpening.closeTime === '24:00' ? 1440 : timeHmToMinutes(dayOpening.closeTime);
    const options: string[] = [];
    for (let m = openM; m <= closeM - stepMin; m += stepMin) {
      options.push(minutesToHm(m));
    }
    return { startTimeOptions: options, openMin: openM, closeMin: closeM };
  }, [isClosedDay, dayOpening, stepMin]);

  // Keep startTime aligned to opening hours & stepMin grid
  useEffect(() => {
    if (!open || isClosedDay || startTimeOptions.length === 0) return;
    if (!startTimeOptions.includes(watchedStartTime)) {
      form.setValue('startTime', startTimeOptions[0], { shouldValidate: false });
    }
  }, [open, isClosedDay, startTimeOptions, watchedStartTime, form]);

  const durationOptions = useMemo(() => {
    if (isClosedDay || !startTimeOptions.includes(watchedStartTime)) {
      return [] as number[];
    }
    const startM = timeHmToMinutes(watchedStartTime);
    const remaining = Math.min(MAX_DURATION_MIN, closeMin - startM);
    const options: number[] = [];
    for (let d = stepMin; d <= remaining; d += stepMin) {
      options.push(d);
    }
    return options;
  }, [isClosedDay, startTimeOptions, watchedStartTime, closeMin, stepMin]);

  // Clamp durationMin if it exceeds remaining opening hours
  useEffect(() => {
    if (!open || durationOptions.length === 0) return;
    if (!durationOptions.includes(watchedDurationMin)) {
      const largestValid = [...durationOptions].reverse().find((d) => d <= watchedDurationMin);
      const fallback =
        largestValid ??
        (durationOptions.includes(90) ? 90 : durationOptions.includes(60) ? 60 : durationOptions[durationOptions.length - 1]);
      form.setValue('durationMin', fallback, { shouldValidate: false });
    }
  }, [open, durationOptions, watchedDurationMin, form]);

  const hasValidSchedule =
    Boolean(selectedPitch) &&
    !isClosedDay &&
    startTimeOptions.includes(watchedStartTime) &&
    durationOptions.includes(watchedDurationMin);

  const endTimeLabel = useMemo(() => {
    if (!hasValidSchedule) return '';
    return minutesToHm(timeHmToMinutes(watchedStartTime) + watchedDurationMin);
  }, [hasValidSchedule, watchedStartTime, watchedDurationMin]);

  const isEndedInPast = useMemo(() => {
    if (!hasValidSchedule) return false;
    const startIso = vnDateTimeLocalToIso(`${watchedDate}T${watchedStartTime}`);
    const endMs = Date.parse(startIso) + watchedDurationMin * 60_000;
    return !Number.isNaN(endMs) && endMs <= Date.now();
  }, [hasValidSchedule, watchedDate, watchedStartTime, watchedDurationMin]);

  const quoteParams = useMemo(() => {
    if (!open || !hasValidSchedule || !selectedPitch) return null;
    return {
      pitchType: selectedPitch.type,
      date: watchedDate,
      startTime: watchedStartTime,
      durationMin: watchedDurationMin,
    };
  }, [open, hasValidSchedule, selectedPitch, watchedDate, watchedStartTime, watchedDurationMin]);

  const priceQuoteQuery = useOwnerPriceQuote(venue.id, quoteParams);
  const priceQuote = priceQuoteQuery.data;

  if (!open) return null;

  const isSaveDisabled =
    isSubmitting ||
    activePitches.length === 0 ||
    isClosedDay ||
    isEndedInPast ||
    !hasValidSchedule ||
    priceQuoteQuery.isLoading ||
    priceQuoteQuery.isError ||
    !priceQuote?.priceAvailable;

  const handleSubmit = form.handleSubmit(async (values) => {
    if (isSaveDisabled) return;
    setBannerError(null);

    const startAt = vnDateTimeLocalToIso(`${values.date}T${values.startTime}`);
    try {
      const response = await createMutation.mutateAsync({
        pitchId: values.pitchId,
        startAt,
        durationMin: values.durationMin,
        customerName: values.customerName,
        phone: values.phone,
        teamName: values.teamName ? values.teamName : null,
      });
      form.reset();
      onCreated(response, values.date);
    } catch (error) {
      const parsed = parseApiError(error);
      if (parsed.status === 409) {
        setBannerError(parsed.message);
        return;
      }
      if (parsed.status === 400) {
        let mappedAny = false;
        for (const [field, msg] of Object.entries(parsed.fieldErrors)) {
          if (field === 'startAt') {
            form.setError('startTime', { type: 'server', message: msg });
            mappedAny = true;
          } else if (
            field === 'pitchId' ||
            field === 'durationMin' ||
            field === 'customerName' ||
            field === 'phone' ||
            field === 'teamName'
          ) {
            form.setError(field, { type: 'server', message: msg });
            mappedAny = true;
          }
        }
        if (!mappedAny) {
          setBannerError(parsed.message);
        }
        return;
      }
      setBannerError(parsed.message);
    }
  });

  const quickDurations = QUICK_DURATIONS.filter((d) => durationOptions.includes(d));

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
        aria-labelledby="manual-booking-modal-title"
        className="flex max-h-[92vh] w-full max-w-lg flex-col rounded-t-2xl bg-white shadow-xl sm:rounded-2xl"
      >
        {/* Mobile drag handle */}
        <div className="flex justify-center pt-2.5 sm:hidden" aria-hidden="true">
          <div className="h-1.5 w-10 rounded-full bg-slate-300" />
        </div>

        {/* Header */}
        <div className="flex items-start justify-between gap-3 border-b border-slate-200 px-5 py-4">
          <div>
            <h2 id="manual-booking-modal-title" className="text-lg font-bold text-slate-900">
              Tạo lịch thủ công
            </h2>
            <p className="mt-0.5 text-xs text-slate-500">
              Dành cho khách gọi điện hoặc đặt trực tiếp tại sân
            </p>
          </div>
          <button
            type="button"
            disabled={isSubmitting}
            onClick={onClose}
            aria-label="Đóng modal tạo lịch"
            className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-slate-500 transition hover:bg-slate-100 hover:text-slate-900 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none disabled:opacity-50"
          >
            <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
            </svg>
          </button>
        </div>

        {/* Body */}
        <form
          id="manual-booking-form"
          onSubmit={handleSubmit}
          noValidate
          className="flex-1 space-y-4 overflow-y-auto px-5 py-4"
        >
          {bannerError && (
            <div
              role="alert"
              className="rounded-xl border border-red-200 bg-red-50 px-3.5 py-3 text-sm font-medium text-red-800"
            >
              {bannerError}
            </div>
          )}

          {activePitches.length === 0 ? (
            <div
              role="alert"
              className="rounded-xl border border-peak-500/40 bg-peak-100/70 px-4 py-3 text-sm text-peak-800"
            >
              Chưa có sân đang hoạt động. Vui lòng bật hoặc tạo sân ở mục{' '}
              <Link to="/owner/pitches" onClick={onClose} className="font-semibold underline">
                Sân
              </Link>
              .
            </div>
          ) : (
            <>
              {/* Pitch */}
              <div>
                <label htmlFor="manual-pitch-id" className="block text-sm font-medium text-slate-700">
                  Sân bóng *
                </label>
                <select
                  id="manual-pitch-id"
                  disabled={isSubmitting}
                  {...form.register('pitchId', { valueAsNumber: true })}
                  className="mt-1.5 min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none disabled:bg-slate-100"
                >
                  {activePitches.map((pitch) => (
                    <option key={pitch.id} value={pitch.id}>
                      {pitch.name} · {formatPitchType(pitch.type)}
                    </option>
                  ))}
                </select>
                {form.formState.errors.pitchId?.message && (
                  <p role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                    {form.formState.errors.pitchId.message}
                  </p>
                )}
              </div>

              {/* Date & Start Time */}
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div>
                  <label htmlFor="manual-date" className="block text-sm font-medium text-slate-700">
                    Ngày đá *
                  </label>
                  <input
                    id="manual-date"
                    type="date"
                    disabled={isSubmitting}
                    {...form.register('date')}
                    className="mt-1.5 min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none disabled:bg-slate-100"
                  />
                  {form.formState.errors.date?.message && (
                    <p role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                      {form.formState.errors.date.message}
                    </p>
                  )}
                </div>

                <div>
                  <label htmlFor="manual-start-time" className="block text-sm font-medium text-slate-700">
                    Giờ bắt đầu *
                  </label>
                  <select
                    id="manual-start-time"
                    disabled={isSubmitting || isClosedDay}
                    {...form.register('startTime')}
                    className="mt-1.5 min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 tabular-nums focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none disabled:bg-slate-100"
                  >
                    {isClosedDay ? (
                      <option value="">Sân nghỉ ngày này</option>
                    ) : (
                      startTimeOptions.map((hm) => (
                        <option key={hm} value={hm}>
                          {hm}
                        </option>
                      ))
                    )}
                  </select>
                  {isEndedInPast ? (
                    <p role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                      Không thể đặt khung giờ đã kết thúc trong quá khứ
                    </p>
                  ) : (
                    form.formState.errors.startTime?.message && (
                      <p role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                        {form.formState.errors.startTime.message}
                      </p>
                    )
                  )}
                </div>
              </div>

              {isClosedDay && /^\d{4}-\d{2}-\d{2}$/.test(watchedDate) && (
                <div
                  role="alert"
                  className="rounded-xl border border-peak-500/40 bg-peak-100/70 px-3.5 py-2.5 text-xs leading-relaxed text-peak-800"
                >
                  Sân nghỉ vào <strong>{formatVnWeekdayDate(watchedDate)}</strong>. Vui lòng chọn
                  ngày khác hoặc mở lại trong mục{' '}
                  <Link to="/owner/opening-hours" onClick={onClose} className="font-semibold underline">
                    Giờ mở cửa
                  </Link>
                  .
                </div>
              )}

              {/* Duration */}
              {!isClosedDay && (
                <div className="space-y-2">
                  <div className="flex items-center justify-between gap-2">
                    <label htmlFor="manual-duration" className="block text-sm font-medium text-slate-700">
                      Thời lượng (tối đa 240 phút) *
                    </label>
                    {openMin < closeMin && (
                      <span className="text-xs text-slate-500 tabular-nums">
                        Mở cửa {minutesToHm(openMin)}–{minutesToHm(closeMin)}
                      </span>
                    )}
                  </div>

                  {quickDurations.length > 0 && (
                    <div className="flex flex-wrap gap-2">
                      {quickDurations.map((d) => {
                        const active = watchedDurationMin === d;
                        return (
                          <button
                            key={d}
                            type="button"
                            disabled={isSubmitting}
                            onClick={() => form.setValue('durationMin', d, { shouldValidate: true })}
                            className={`min-h-[44px] rounded-full border px-4 py-2 text-xs font-semibold tabular-nums transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                              active
                                ? 'border-turf-700 bg-turf-700 text-white'
                                : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                            }`}
                          >
                            {d} phút
                          </button>
                        );
                      })}
                    </div>
                  )}

                  <select
                    id="manual-duration"
                    disabled={isSubmitting || durationOptions.length === 0}
                    {...form.register('durationMin', { valueAsNumber: true })}
                    className="min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 tabular-nums focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none disabled:bg-slate-100"
                  >
                    {durationOptions.map((d) => (
                      <option key={d} value={d}>
                        {d} phút (kết thúc lúc {minutesToHm(timeHmToMinutes(watchedStartTime) + d)})
                      </option>
                    ))}
                  </select>
                  {form.formState.errors.durationMin?.message && (
                    <p role="alert" className="text-xs font-medium text-red-600">
                      {form.formState.errors.durationMin.message}
                    </p>
                  )}
                </div>
              )}

              {/* Live Price Quote */}
              {hasValidSchedule && (
                <div aria-live="polite">
                  {priceQuoteQuery.isLoading ? (
                    <div className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm text-slate-600">
                      Đang tính giá dự kiến...
                    </div>
                  ) : priceQuoteQuery.isError ? (
                    <div
                      role="alert"
                      className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800"
                    >
                      Không thể tính giá dự kiến: {parseApiError(priceQuoteQuery.error).message}
                    </div>
                  ) : priceQuote?.priceAvailable && priceQuote.total !== null ? (
                    <div className="space-y-2 rounded-xl border border-turf-200 bg-turf-50 px-4 py-3">
                      <div className="flex items-center justify-between gap-2">
                        <div>
                          <p className="text-xs font-medium text-slate-600">
                            Giá tạm tính ({watchedStartTime} – {endTimeLabel})
                          </p>
                          <p className="text-[11px] text-slate-500">
                            {formatVnWeekdayDate(watchedDate)} · {watchedDurationMin} phút
                          </p>
                        </div>
                        <span className="text-xl font-bold text-turf-700 tabular-nums">
                          {formatVnd(priceQuote.total)}
                        </span>
                      </div>
                      {priceQuote.segments.length > 1 && (
                        <ul className="space-y-1 border-t border-turf-200/80 pt-2 text-xs text-slate-600 tabular-nums">
                          {priceQuote.segments.map((seg) => (
                            <li key={`${seg.from}-${seg.to}`} className="flex justify-between gap-2">
                              <span>
                                {seg.from}–{seg.to} ({seg.minutes} phút
                                {seg.label ? ` · ${seg.label}` : ''})
                              </span>
                              <span className="font-medium text-slate-800">
                                {formatVnd(seg.amount)}
                              </span>
                            </li>
                          ))}
                        </ul>
                      )}
                    </div>
                  ) : (
                    <div
                      role="alert"
                      className="space-y-1.5 rounded-xl border border-peak-500/40 bg-peak-100/80 px-4 py-3 text-xs leading-relaxed text-peak-800"
                    >
                      <p className="font-semibold">
                        Khung giờ này chưa có quy tắc giá
                        {priceQuote?.missing && priceQuote.missing.length > 0
                          ? ` (${priceQuote.missing.map((g) => `${g.from}–${g.to}`).join(', ')})`
                          : ''}
                        .
                      </p>
                      <p>
                        Hãy thêm quy tắc giá ở mục{' '}
                        <Link
                          to="/owner/pricing"
                          onClick={onClose}
                          className="font-semibold underline"
                        >
                          Bảng giá
                        </Link>{' '}
                        trước khi lưu lịch.
                      </p>
                    </div>
                  )}
                </div>
              )}

              {/* Customer Info */}
              <div className="space-y-4 border-t border-slate-200 pt-4">
                <Input
                  id="manual-customer-name"
                  label="Tên khách hàng *"
                  placeholder="Ví dụ: Phạm Văn Bình"
                  autoComplete="name"
                  disabled={isSubmitting}
                  error={form.formState.errors.customerName?.message}
                  {...form.register('customerName')}
                />
                <Input
                  id="manual-phone"
                  label="Số điện thoại *"
                  type="tel"
                  inputMode="tel"
                  autoComplete="tel"
                  placeholder="0901 234 567"
                  hint="Hỗ trợ định dạng 0901 234 567 hoặc +84 901 234 567"
                  disabled={isSubmitting}
                  error={form.formState.errors.phone?.message}
                  {...form.register('phone')}
                />
                <Input
                  id="manual-team-name"
                  label="Tên đội (tùy chọn)"
                  placeholder="Ví dụ: FC Đêm Muộn"
                  disabled={isSubmitting}
                  error={form.formState.errors.teamName?.message}
                  {...form.register('teamName')}
                />
              </div>
            </>
          )}
        </form>

        {/* Sticky Footer */}
        <div className="flex flex-col-reverse gap-2.5 border-t border-slate-200 bg-white px-5 py-4 pb-[max(1rem,env(safe-area-inset-bottom))] sm:flex-row sm:justify-end sm:rounded-b-2xl">
          <Button type="button" variant="secondary" disabled={isSubmitting} onClick={onClose}>
            Hủy
          </Button>
          <Button
            type="submit"
            form="manual-booking-form"
            loading={isSubmitting}
            disabled={isSaveDisabled}
          >
            {isSubmitting ? 'Đang lưu lịch...' : 'Lưu lịch đặt'}
          </Button>
        </div>
      </div>
    </div>
  );
}
