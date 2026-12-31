import { useEffect, useMemo, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { parseApiError } from '../api/client';
import {
  BookingBottomSheet,
  type SelectedBookingSlot,
} from '../components/BookingBottomSheet';
import {
  BookingConflictModal,
  type ConflictFailedSlot,
  type SuggestedSlotOption,
} from '../components/BookingConflictModal';
import { ErrorBanner } from '../components/ErrorBanner';
import { LoadingSpinner } from '../components/LoadingSpinner';
import { PriceRulesTable } from '../components/PriceRulesTable';
import { usePublicAvailability, usePublicVenue } from '../hooks/usePublicVenue';
import { useRetryCooldown } from '../hooks/useRetryCooldown';
import type { CreatePublicBookingResponse, OpeningHourDto, PitchType } from '../types/api';
import { formatPitchType, formatTimeHm, formatVnd, shiftDateString } from '../utils/format';
import { formatPhoneDisplay } from '../utils/phone';
import {
  formatVnDateChip,
  formatVnWeekdayDate,
  getIsoWeekdayFromDateStr,
  getVnTodayDateString,
  isSlotPeak,
  timeHmToMinutes,
} from '../utils/vietnamTime';

const PITCH_TYPE_ORDER: PitchType[] = ['FIVE', 'SEVEN', 'ELEVEN'];
const CANDIDATE_DURATIONS = [60, 90, 120];
const MAX_VISIBLE_DATE_CHIPS = 14;

export function PublicVenuePage() {
  const { slug } = useParams<{ slug: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const venueQuery = usePublicVenue(slug);
  const venue = venueQuery.data;

  const todayStr = useMemo(() => getVnTodayDateString(0), []);
  const maxDateStr = useMemo(
    () => (venue ? shiftDateString(todayStr, venue.maxAdvanceDays) : todayStr),
    [todayStr, venue],
  );

  const [selectedDate, setSelectedDate] = useState<string>(todayStr);
  const [selectedPitchType, setSelectedPitchType] = useState<PitchType | null>(null);
  const [selectedDurationMin, setSelectedDurationMin] = useState<number | null>(null);
  const [priceTableOpen, setPriceTableOpen] = useState(false);

  const [bookingSlot, setBookingSlot] = useState<SelectedBookingSlot | null>(null);
  const [conflictState, setConflictState] = useState<{
    message: string;
    failedSlot: ConflictFailedSlot;
  } | null>(null);
  const {
    remainingSeconds: availCooldownSec,
    isCoolingDown: isAvailCoolingDown,
    startCooldown: startAvailCooldown,
  } = useRetryCooldown(3600);

  const availablePitchTypes = useMemo<PitchType[]>(() => {
    if (!venue) return [];
    const present = new Set(venue.pitches.filter((p) => p.active).map((p) => p.type));
    return PITCH_TYPE_ORDER.filter((type) => present.has(type));
  }, [venue]);

  const validDurations = useMemo<number[]>(() => {
    if (!venue) return [];
    return CANDIDATE_DURATIONS.filter((d) => d % venue.slotStepMin === 0);
  }, [venue]);

  const effectiveDate = useMemo(() => {
    if (selectedDate < todayStr) return todayStr;
    if (venue && selectedDate > maxDateStr) return maxDateStr;
    return selectedDate;
  }, [selectedDate, todayStr, maxDateStr, venue]);

  const effectivePitchType: PitchType | undefined = useMemo(() => {
    if (selectedPitchType && availablePitchTypes.includes(selectedPitchType)) {
      return selectedPitchType;
    }
    return availablePitchTypes[0];
  }, [selectedPitchType, availablePitchTypes]);

  const effectiveDurationMin: number = useMemo(() => {
    if (selectedDurationMin && validDurations.includes(selectedDurationMin)) {
      return selectedDurationMin;
    }
    if (validDurations.includes(90)) return 90;
    return validDurations[0] ?? 60;
  }, [selectedDurationMin, validDurations]);

  const openingHourMap = useMemo(() => {
    const map = new Map<number, OpeningHourDto>();
    for (const oh of venue?.openingHours ?? []) {
      map.set(oh.weekday, oh);
    }
    return map;
  }, [venue?.openingHours]);

  const selectedWeekday = getIsoWeekdayFromDateStr(effectiveDate);
  const selectedOpeningHour = openingHourMap.get(selectedWeekday) ?? null;
  const isClosedDay = Boolean(venue) && !selectedOpeningHour;

  const dateChips = useMemo(() => {
    if (!venue) return [];
    const totalDays = Math.min(MAX_VISIBLE_DATE_CHIPS, venue.maxAdvanceDays + 1);
    return Array.from({ length: totalDays }, (_, idx) => {
      const dateStr = shiftDateString(todayStr, idx);
      const chip = formatVnDateChip(dateStr, todayStr);
      const isClosed = !openingHourMap.has(getIsoWeekdayFromDateStr(dateStr));
      return { dateStr, ...chip, isClosed };
    });
  }, [venue, todayStr, openingHourMap]);

  const isSelectedDateBeyondChips =
    dateChips.length > 0 && !dateChips.some((c) => c.dateStr === effectiveDate);

  const nextOpenDateStr = useMemo(() => {
    if (!venue) return null;
    for (let i = 1; i <= venue.maxAdvanceDays; i++) {
      const candidate = shiftDateString(effectiveDate, i);
      if (candidate > maxDateStr) break;
      if (openingHourMap.has(getIsoWeekdayFromDateStr(candidate))) {
        return candidate;
      }
    }
    return null;
  }, [venue, effectiveDate, maxDateStr, openingHourMap]);

  const availabilityQuery = usePublicAvailability({
    slug,
    date: effectiveDate,
    durationMin: effectiveDurationMin,
    pitchType: effectivePitchType,
    enabled: Boolean(venue && effectivePitchType && !isClosedDay),
    refetchOnWindowFocus: !isAvailCoolingDown,
  });

  useEffect(() => {
    if (!availabilityQuery.isError) return;
    const parsed = parseApiError(availabilityQuery.error);
    if (parsed.status === 429 || parsed.status === 503) {
      startAvailCooldown(parsed.retryAfterSeconds);
    }
  }, [availabilityQuery.isError, availabilityQuery.error, startAvailCooldown]);

  const suggestedConflictSlots = useMemo<SuggestedSlotOption[]>(() => {
    if (!conflictState || !availabilityQuery.data || !venue) return [];
    const targetMin = timeHmToMinutes(conflictState.failedSlot.startTime);
    const options: (SuggestedSlotOption & { distance: number })[] = [];

    for (const pitch of availabilityQuery.data.pitches) {
      for (const slot of pitch.slots) {
        const slotMin = timeHmToMinutes(slot.startTime);
        const samePitchPenalty = pitch.pitchId === conflictState.failedSlot.pitchId ? 0 : 1;
        options.push({
          pitchId: pitch.pitchId,
          pitchName: pitch.name,
          pitchType: pitch.type,
          slot,
          isPeak: isSlotPeak(pitch.type, effectiveDate, slot.startTime, slot.endTime, venue.priceRules),
          distance: Math.abs(slotMin - targetMin) * 2 + samePitchPenalty,
        });
      }
    }

    return options
      .sort((a, b) => a.distance - b.distance)
      .slice(0, 3)
      .map(({ distance: _unused, ...rest }) => rest);
  }, [conflictState, availabilityQuery.data, venue, effectiveDate]);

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

  if (!venue) {
    return null;
  }

  const formattedPhone = formatPhoneDisplay(venue.phone);
  const pitches = availabilityQuery.data?.pitches ?? [];
  const hasAnyAvailableSlot = pitches.some((p) => p.slots.length > 0);

  const handleBookingSuccess = (response: CreatePublicBookingResponse) => {
    setBookingSlot(null);
    void queryClient.invalidateQueries({ queryKey: ['public-availability', venue.slug] });
    navigate(`/bookings/${response.cancelToken}`, { state: { justBooked: true } });
  };

  const handleBookingConflict = (message: string, failedSlot: SelectedBookingSlot) => {
    setBookingSlot(null);
    setConflictState({
      message,
      failedSlot: {
        pitchId: failedSlot.pitchId,
        pitchName: failedSlot.pitchName,
        pitchType: failedSlot.pitchType,
        date: failedSlot.date,
        durationMin: failedSlot.durationMin,
        startTime: failedSlot.slot.startTime,
        endTime: failedSlot.slot.endTime,
      },
    });
    void availabilityQuery.refetch();
  };

  const handlePickAlternative = (option: SuggestedSlotOption) => {
    setConflictState(null);
    setBookingSlot({
      pitchId: option.pitchId,
      pitchName: option.pitchName,
      pitchType: option.pitchType,
      date: effectiveDate,
      durationMin: effectiveDurationMin,
      slot: option.slot,
      isPeak: option.isPeak,
    });
  };

  return (
    <div className="min-h-screen bg-slate-50 pb-12">
      {/* Sticky Header */}
      <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur-sm">
        <div className="mx-auto flex h-14 max-w-lg items-center justify-between px-4">
          <div className="flex min-w-0 items-center gap-2.5">
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-turf-700 text-white">
              <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9">
                <circle cx="12" cy="12" r="9" />
                <path strokeLinecap="round" strokeLinejoin="round" d="M12 7.5l3.5 2.5-1.3 4.2H9.8L8.5 10 12 7.5z" />
              </svg>
            </div>
            <span className="truncate text-base font-bold tracking-tight text-slate-900">
              Sân Bóng Mini
            </span>
          </div>
          {venue.phone && (
            <a
              href={`tel:${venue.phone}`}
              aria-label={`Gọi ${formattedPhone}`}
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

      <main className="mx-auto w-full max-w-lg space-y-5 px-4 pt-4">
        {/* Venue Info Card */}
        <section className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <div className="space-y-1.5">
            {selectedOpeningHour ? (
              <span className="inline-flex items-center gap-1.5 rounded-full bg-turf-100 px-2.5 py-0.5 text-xs font-semibold text-turf-800 tabular-nums">
                <span className="h-1.5 w-1.5 rounded-full bg-turf-600" aria-hidden="true" />
                Mở cửa · {formatTimeHm(selectedOpeningHour.openTime)} – {formatTimeHm(selectedOpeningHour.closeTime, true)}
              </span>
            ) : (
              <span className="inline-flex items-center gap-1.5 rounded-full bg-peak-100 px-2.5 py-0.5 text-xs font-semibold text-peak-800">
                <span className="h-1.5 w-1.5 rounded-full bg-peak-500" aria-hidden="true" />
                Sân nghỉ ngày {formatVnWeekdayDate(effectiveDate)}
              </span>
            )}

            <h1 className="pt-0.5 text-xl font-bold tracking-tight text-slate-900">{venue.name}</h1>

            {venue.address && (
              <p className="flex items-start gap-1.5 text-xs leading-relaxed text-slate-600">
                <svg className="mt-0.5 h-4 w-4 shrink-0 text-turf-700" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                  <path strokeLinecap="round" strokeLinejoin="round" d="M12 21s7-5.5 7-11a7 7 0 10-14 0c0 5.5 7 11 7 11z" />
                  <circle cx="12" cy="10" r="2.5" />
                </svg>
                <span>{venue.address}</span>
              </p>
            )}
          </div>

          {venue.phone && (
            <a
              href={`tel:${venue.phone}`}
              className="mt-3.5 flex min-h-[44px] w-full items-center justify-center gap-2 rounded-lg border border-turf-200 bg-turf-50 px-4 text-sm font-semibold text-turf-800 transition hover:bg-turf-100 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
            >
              <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  d="M22 16.92v3a2 2 0 01-2.18 2 19.79 19.79 0 01-8.63-3.07 19.5 19.5 0 01-6-6 19.79 19.79 0 01-3.07-8.67A2 2 0 014.11 2h3a2 2 0 012 1.72c.127.96.362 1.903.7 2.81a2 2 0 01-.45 2.11L8.09 9.91a16 16 0 006 6l1.27-1.27a2 2 0 012.11-.45c.907.338 1.85.573 2.81.7A2 2 0 0122 16.92z"
                />
              </svg>
              <span className="tabular-nums">Gọi {formattedPhone}</span>
            </a>
          )}
        </section>

        {/* Date Strip */}
        <section aria-label="Chọn ngày đặt sân" className="space-y-2.5">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-sm font-bold text-slate-900">Chọn ngày</h2>
            <span className="text-xs font-medium text-slate-500 tabular-nums">
              {formatVnWeekdayDate(effectiveDate)}
            </span>
          </div>

          <div className="flex gap-2 overflow-x-auto pb-1">
            {dateChips.map((chip) => {
              const isSelected = chip.dateStr === effectiveDate;
              return (
                <button
                  key={chip.dateStr}
                  type="button"
                  onClick={() => setSelectedDate(chip.dateStr)}
                  aria-pressed={isSelected}
                  className={`flex min-h-[48px] shrink-0 flex-col items-center justify-center rounded-full border px-4 py-1.5 text-center transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                    isSelected
                      ? 'border-turf-700 bg-turf-700 text-white shadow-sm'
                      : chip.isClosed
                        ? 'border-slate-200 bg-slate-100 text-slate-500 hover:bg-slate-200/70'
                        : 'border-slate-200 bg-white text-slate-900 hover:border-turf-200 hover:bg-turf-50/50'
                  }`}
                >
                  <span className="text-xs font-semibold whitespace-nowrap">
                    {chip.weekdayLabel} · <span className="tabular-nums">{chip.shortDate}</span>
                  </span>
                  {chip.isClosed && (
                    <span
                      className={`text-[10px] font-medium ${
                        isSelected ? 'text-turf-100' : 'text-peak-800'
                      }`}
                    >
                      Nghỉ
                    </span>
                  )}
                </button>
              );
            })}
          </div>

          {venue.maxAdvanceDays >= MAX_VISIBLE_DATE_CHIPS && (
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2">
              <label htmlFor="custom-date-picker" className="text-xs font-medium text-slate-700">
                Chọn ngày khác (tối đa {venue.maxAdvanceDays} ngày)
              </label>
              <div className="flex items-center gap-2">
                {isSelectedDateBeyondChips && (
                  <span className="rounded-full bg-turf-100 px-2.5 py-0.5 text-[11px] font-semibold text-turf-800 tabular-nums">
                    {formatVnWeekdayDate(effectiveDate)}
                  </span>
                )}
                <input
                  id="custom-date-picker"
                  type="date"
                  min={todayStr}
                  max={maxDateStr}
                  value={effectiveDate}
                  onChange={(e) => {
                    const next = e.target.value;
                    if (next && next >= todayStr && next <= maxDateStr) {
                      setSelectedDate(next);
                    }
                  }}
                  className="min-h-[40px] rounded-lg border border-slate-300 bg-white px-2.5 text-xs font-medium text-slate-900 tabular-nums focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none"
                />
              </div>
            </div>
          )}
        </section>

        {/* Pitch Type & Duration Chips */}
        {availablePitchTypes.length > 0 && (
          <section className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <p className="mb-1.5 text-xs font-semibold text-slate-700">Loại sân</p>
              <div className="flex flex-wrap gap-2" role="group" aria-label="Chọn loại sân">
                {availablePitchTypes.map((type) => {
                  const isActive = effectivePitchType === type;
                  return (
                    <button
                      key={type}
                      type="button"
                      onClick={() => setSelectedPitchType(type)}
                      aria-pressed={isActive}
                      className={`min-h-[44px] rounded-full border px-4 text-sm font-semibold transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                        isActive
                          ? 'border-turf-700 bg-turf-700 text-white shadow-xs'
                          : 'border-slate-200 bg-white text-slate-900 hover:bg-slate-50'
                      }`}
                    >
                      {formatPitchType(type)}
                    </button>
                  );
                })}
              </div>
            </div>

            <div>
              <p className="mb-1.5 text-xs font-semibold text-slate-700">Thời lượng</p>
              <div className="flex flex-wrap gap-2" role="group" aria-label="Chọn thời lượng">
                {validDurations.map((duration) => {
                  const isActive = effectiveDurationMin === duration;
                  return (
                    <button
                      key={duration}
                      type="button"
                      onClick={() => setSelectedDurationMin(duration)}
                      aria-pressed={isActive}
                      className={`min-h-[44px] rounded-full border px-4 text-sm font-semibold tabular-nums transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                        isActive
                          ? 'border-turf-700 bg-turf-700 text-white shadow-xs'
                          : 'border-slate-200 bg-white text-slate-900 hover:bg-slate-50'
                      }`}
                    >
                      {duration} phút
                    </button>
                  );
                })}
              </div>
            </div>
          </section>
        )}

        {/* Available Slots Section */}
        <section aria-label="Danh sách khung giờ trống" className="min-h-[260px] space-y-3">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-sm font-bold text-slate-900">
              Khung giờ trống · {formatVnWeekdayDate(effectiveDate)}
            </h2>
            {availabilityQuery.isFetching && !availabilityQuery.isLoading && (
              <span className="text-xs font-medium text-turf-700">Đang cập nhật...</span>
            )}
          </div>

          {availablePitchTypes.length === 0 ? (
            <div className="rounded-xl border border-slate-200 bg-white p-6 text-center shadow-xs">
              <p className="text-base font-bold text-slate-900">Cụm sân chưa mở sân nào</p>
              <p className="mt-1 text-sm text-slate-600">
                Vui lòng quay lại sau hoặc liên hệ trực tiếp số điện thoại của sân để được hỗ trợ.
              </p>
            </div>
          ) : isClosedDay ? (
            <div className="rounded-xl border border-peak-500/40 bg-peak-100/60 p-6 text-center shadow-xs">
              <p className="text-base font-bold text-peak-800">Sân nghỉ</p>
              <p className="mt-1.5 text-sm text-slate-700">
                Cụm sân không mở cửa vào {formatVnWeekdayDate(effectiveDate)}. Vui lòng chọn ngày khác.
              </p>
              {nextOpenDateStr && (
                <button
                  type="button"
                  onClick={() => setSelectedDate(nextOpenDateStr)}
                  className="mt-4 inline-flex min-h-[44px] items-center justify-center rounded-lg bg-turf-700 px-4 text-sm font-semibold text-white transition hover:bg-turf-800 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
                >
                  Chuyển sang {formatVnWeekdayDate(nextOpenDateStr)}
                </button>
              )}
            </div>
          ) : availabilityQuery.isLoading ? (
            <div className="space-y-4" aria-busy="true" aria-label="Đang tải khung giờ trống">
              {[0, 1].map((skeletonIdx) => (
                <div key={skeletonIdx} className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs">
                  <div className="mb-3 h-5 w-32 animate-pulse rounded bg-slate-200" />
                  <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3">
                    {Array.from({ length: 6 }).map((_, cellIdx) => (
                      <div key={cellIdx} className="h-16 animate-pulse rounded-lg bg-slate-100" />
                    ))}
                  </div>
                </div>
              ))}
            </div>
          ) : availabilityQuery.isError ? (
            <ErrorBanner
              title="Không thể tải danh sách giờ trống"
              message={parseApiError(availabilityQuery.error).message}
              onRetry={() => availabilityQuery.refetch()}
              retryDisabled={isAvailCoolingDown}
              retryLabel={isAvailCoolingDown ? `Thử lại sau ${availCooldownSec}s` : 'Thử lại'}
            />
          ) : !hasAnyAvailableSlot ? (
            <div className="rounded-xl border border-slate-200 bg-white p-6 text-center shadow-xs">
              <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-slate-100 text-slate-500">
                <svg className="h-6 w-6" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
                  <rect x="3" y="4" width="18" height="18" rx="2" />
                  <path strokeLinecap="round" d="M16 2v4M8 2v4M3 10h18M9 15h6" />
                </svg>
              </div>
              <p className="mt-3 text-base font-bold text-slate-900">Không còn khung giờ trống</p>
              <p className="mt-1 text-sm text-slate-600">
                Tất cả khung giờ cho lựa chọn hiện tại đã kín. Bạn hãy thử đổi ngày, thời lượng hoặc loại sân khác nhé.
              </p>
              <div className="mt-4 flex flex-wrap justify-center gap-2">
                {effectiveDate < maxDateStr && (
                  <button
                    type="button"
                    onClick={() => setSelectedDate(shiftDateString(effectiveDate, 1))}
                    className="min-h-[44px] rounded-lg bg-turf-700 px-4 text-sm font-semibold text-white transition hover:bg-turf-800 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
                  >
                    Xem ngày tiếp theo
                  </button>
                )}
                {validDurations.includes(60) && effectiveDurationMin !== 60 && (
                  <button
                    type="button"
                    onClick={() => setSelectedDurationMin(60)}
                    className="min-h-[44px] rounded-lg border border-slate-300 bg-white px-4 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
                  >
                    Thử 60 phút
                  </button>
                )}
              </div>
            </div>
          ) : (
            <div className="space-y-4">
              {pitches.map((pitch) => (
                <div
                  key={pitch.pitchId}
                  className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs"
                >
                  <div className="mb-3 flex items-center justify-between gap-2">
                    <div className="flex min-w-0 items-center gap-2">
                      <h3 className="truncate text-base font-bold text-slate-900">{pitch.name}</h3>
                      <span className="shrink-0 rounded-full bg-slate-100 px-2 py-0.5 text-[11px] font-semibold text-slate-600">
                        {formatPitchType(pitch.type)}
                      </span>
                    </div>
                    {pitch.slots.length > 0 ? (
                      <span className="shrink-0 text-xs font-medium text-turf-700 tabular-nums">
                        {pitch.slots.length} giờ trống
                      </span>
                    ) : (
                      <span className="shrink-0 rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-500">
                        Hết chỗ
                      </span>
                    )}
                  </div>

                  {pitch.slots.length === 0 ? (
                    <p className="rounded-lg border border-dashed border-slate-200 bg-slate-50 px-3 py-4 text-center text-sm text-slate-500">
                      Hết chỗ cho lựa chọn này
                    </p>
                  ) : (
                    <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3">
                      {pitch.slots.map((slot) => {
                        const isPeak = isSlotPeak(
                          pitch.type,
                          effectiveDate,
                          slot.startTime,
                          slot.endTime,
                          venue.priceRules,
                        );
                        return (
                          <button
                            key={`${pitch.pitchId}-${slot.startAt}`}
                            type="button"
                            onClick={() =>
                              setBookingSlot({
                                pitchId: pitch.pitchId,
                                pitchName: pitch.name,
                                pitchType: pitch.type,
                                date: effectiveDate,
                                durationMin: effectiveDurationMin,
                                slot,
                                isPeak,
                              })
                            }
                            className={`flex min-h-[68px] flex-col items-start justify-between rounded-lg border px-3 py-2 text-left transition active:scale-[0.98] focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                              isPeak
                                ? 'border-peak-500/50 bg-peak-100/25 hover:border-peak-600 hover:bg-peak-100/50'
                                : 'border-slate-200 bg-white hover:border-turf-600 hover:bg-turf-50'
                            }`}
                          >
                            <div className="flex w-full items-center justify-between gap-1">
                              <span className="text-sm font-bold text-slate-900 tabular-nums">
                                {slot.startTime}
                              </span>
                              {isPeak && (
                                <span className="rounded-full bg-peak-100 px-1.5 py-0.5 text-[10px] font-semibold text-peak-800 whitespace-nowrap">
                                  Cao điểm
                                </span>
                              )}
                            </div>
                            <span className="text-[11px] text-slate-500 tabular-nums">
                              {slot.startTime} – {slot.endTime}
                            </span>
                            <span className="text-xs font-bold text-turf-700 tabular-nums">
                              {formatVnd(slot.price)}
                            </span>
                          </button>
                        );
                      })}
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </section>

        {/* Collapsible Pricing Section */}
        <section className="rounded-xl border border-slate-200 bg-white shadow-xs">
          <button
            type="button"
            aria-expanded={priceTableOpen}
            aria-controls="venue-price-table-panel"
            onClick={() => setPriceTableOpen((prev) => !prev)}
            className="flex min-h-[48px] w-full items-center justify-between px-4 py-3 text-left text-sm font-bold text-slate-900 transition hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
          >
            <span>Bảng giá tham khảo</span>
            <svg
              className={`h-5 w-5 text-slate-500 transition-transform ${priceTableOpen ? 'rotate-180' : ''}`}
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
            >
              <path strokeLinecap="round" strokeLinejoin="round" d="M6 9l6 6 6-6" />
            </svg>
          </button>
          {priceTableOpen && (
            <div id="venue-price-table-panel" className="border-t border-slate-200 p-3">
              <PriceRulesTable rules={venue.priceRules} />
            </div>
          )}
        </section>

        {/* Brief Venue Policy Footer */}
        <section className="rounded-xl border border-slate-200 bg-white p-4 text-xs text-slate-600 shadow-xs">
          <div className="flex flex-wrap gap-x-4 gap-y-1.5">
            <span>
              Đặt trước tối thiểu: <strong className="text-slate-900 tabular-nums">{venue.minNoticeMin} phút</strong>
            </span>
            <span>
              Đặt trước tối đa: <strong className="text-slate-900 tabular-nums">{venue.maxAdvanceDays} ngày</strong>
            </span>
            <span>
              Hủy miễn phí trước: <strong className="text-slate-900 tabular-nums">{venue.cancelBeforeHours} giờ</strong>
            </span>
          </div>
        </section>

        <footer className="pt-2 text-center text-xs text-slate-500">
          Bạn là chủ cụm sân?{' '}
          <Link to="/login" className="font-semibold text-turf-700 hover:text-turf-800 hover:underline">
            Đăng nhập quản lý
          </Link>
        </footer>
      </main>

      {/* Bottom Sheet (A3) */}
      <BookingBottomSheet
        open={Boolean(bookingSlot)}
        venue={venue}
        selectedSlot={bookingSlot}
        onClose={() => setBookingSlot(null)}
        onSuccess={handleBookingSuccess}
        onConflict={handleBookingConflict}
      />

      {/* Conflict Modal (A6) */}
      <BookingConflictModal
        open={Boolean(conflictState)}
        message={conflictState?.message ?? ''}
        failedSlot={conflictState?.failedSlot ?? null}
        suggestedSlots={suggestedConflictSlots}
        isRefreshing={availabilityQuery.isFetching}
        onPickAlternative={handlePickAlternative}
        onClose={() => setConflictState(null)}
      />
    </div>
  );
}
