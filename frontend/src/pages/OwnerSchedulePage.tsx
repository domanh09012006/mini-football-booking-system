import { useMemo, useState } from 'react';
import { extractApiErrorMessage } from '../api/client';
import { BookingDetailDrawer } from '../components/BookingDetailDrawer';
import { EmptyState } from '../components/EmptyState';
import { ErrorBanner } from '../components/ErrorBanner';
import { LoadingSpinner } from '../components/LoadingSpinner';
import { ManualBookingLinkModal } from '../components/ManualBookingLinkModal';
import { ManualBookingModal } from '../components/ManualBookingModal';
import { StatusBadge } from '../components/StatusBadge';
import { VenueOnboardingCard } from '../components/VenueOnboardingCard';
import { Button } from '../components/ui/Button';
import { useToast } from '../components/ui/Toast';
import { useCurrentVenue } from '../hooks/useCurrentVenue';
import {
  useOwnerBookings,
  useOwnerOpeningHours,
  useOwnerPitches,
  useOwnerPriceRules,
} from '../hooks/useOwnerData';
import type {
  BookingStatus,
  CreateManualBookingResponse,
  OwnerBookingDto,
  OwnerPitchResponse,
} from '../types/api';
import {
  formatBookingSource,
  formatPitchType,
  formatVnd,
  getZonedHm,
  shiftDateString,
} from '../utils/format';
import { formatMaskedPhone } from '../utils/phone';
import {
  formatVnWeekdayDate,
  getIsoWeekdayFromDateStr,
  getVnTodayDateString,
  isPeakPriceLabel,
  timeHmToMinutes,
  vnDateTimeLocalToIso,
} from '../utils/vietnamTime';

const DEFAULT_START_MIN = 6 * 60; // 06:00
const END_OF_DAY_MIN = 24 * 60; // 24:00

interface PlacedBooking {
  booking: OwnerBookingDto;
  startSlot: number;
  rowSpan: number;
  startLabel: string;
  endLabel: string;
}

const CARD_STYLE: Record<BookingStatus, string> = {
  CONFIRMED: 'border-turf-600 bg-turf-100 text-turf-800 hover:bg-turf-200/75',
  COMPLETED: 'border-slate-500 bg-slate-200 text-slate-700 hover:bg-slate-300/60',
  NO_SHOW: 'border-red-600 bg-red-100 text-red-800 hover:bg-red-200/70',
  CANCELLED: 'border-slate-300 bg-slate-100 text-slate-500 hover:bg-slate-200/60',
};

function minutesToHm(totalMinutes: number): string {
  if (totalMinutes >= END_OF_DAY_MIN) return '24:00';
  const hh = Math.floor(totalMinutes / 60);
  const mm = totalMinutes % 60;
  return `${String(hh).padStart(2, '0')}:${String(mm).padStart(2, '0')}`;
}

function resolveBookingTimes(booking: OwnerBookingDto, timeZone: string, selectedDate: string) {
  const startHm = getZonedHm(booking.startAt, timeZone);
  const endHm = getZonedHm(booking.endAt, timeZone);
  const startLabel = booking.startTime || startHm.hm;
  const endLabel =
    booking.endTime || (endHm.dateStr > selectedDate && endHm.hm === '00:00' ? '24:00' : endHm.hm);
  return { startLabel, endLabel, startHm, endHm };
}

function toGridSlotIndex(
  isoString: string,
  timeZone: string,
  selectedDate: string,
  gridStartMin: number,
  stepMin: number,
  totalSlots: number,
  isEnd: boolean,
): number {
  const { hour, minute, dateStr } = getZonedHm(isoString, timeZone);
  if (dateStr < selectedDate) return 0;
  if (dateStr > selectedDate) return totalSlots;
  const minsFromStart = hour * 60 + minute - gridStartMin;
  const slot = isEnd ? Math.ceil(minsFromStart / stepMin) : Math.floor(minsFromStart / stepMin);
  return Math.max(0, Math.min(totalSlots, slot));
}

function buildPitchGridMap(
  pitches: OwnerPitchResponse[],
  bookings: OwnerBookingDto[],
  timeZone: string,
  selectedDate: string,
  gridStartMin: number,
  stepMin: number,
  totalSlots: number,
) {
  const startCellMap = new Map<string, PlacedBooking>();
  const occupiedCells = new Set<string>();

  // Prioritize non-cancelled bookings so cancelled ones never hide active bookings in the grid
  const ordered = [...bookings].sort((a, b) => {
    const aCancelled = a.status === 'CANCELLED' ? 1 : 0;
    const bCancelled = b.status === 'CANCELLED' ? 1 : 0;
    if (aCancelled !== bCancelled) return aCancelled - bCancelled;
    return a.startAt.localeCompare(b.startAt);
  });

  for (const pitch of pitches) {
    const pitchBookings = ordered.filter((b) => b.pitchId === pitch.id);
    for (const booking of pitchBookings) {
      const startSlot = toGridSlotIndex(
        booking.startAt,
        timeZone,
        selectedDate,
        gridStartMin,
        stepMin,
        totalSlots,
        false,
      );
      const endSlot = toGridSlotIndex(
        booking.endAt,
        timeZone,
        selectedDate,
        gridStartMin,
        stepMin,
        totalSlots,
        true,
      );
      const rowSpan = Math.max(1, endSlot - startSlot);

      let collides = false;
      for (let s = startSlot; s < startSlot + rowSpan; s++) {
        if (occupiedCells.has(`${pitch.id}-${s}`)) {
          collides = true;
          break;
        }
      }
      if (collides) continue;

      for (let s = startSlot; s < startSlot + rowSpan; s++) {
        occupiedCells.add(`${pitch.id}-${s}`);
      }

      const { startLabel, endLabel } = resolveBookingTimes(booking, timeZone, selectedDate);
      startCellMap.set(`${pitch.id}-${startSlot}`, {
        booking,
        startSlot,
        rowSpan,
        startLabel,
        endLabel,
      });
    }
  }

  return { startCellMap, occupiedCells };
}

export function OwnerSchedulePage() {
  const { showToast } = useToast();
  const { currentVenue } = useCurrentVenue();

  const today = useMemo(() => getVnTodayDateString(0), []);
  const [selectedDate, setSelectedDate] = useState(today);
  const [selectedBookingState, setSelectedBookingState] = useState<{
    id: number;
    fallback: OwnerBookingDto;
  } | null>(null);
  const [manualModalState, setManualModalState] = useState<{
    open: boolean;
    pitchId?: number;
    date: string;
    startTime?: string;
  }>({ open: false, date: today });
  const [createdLinkState, setCreatedLinkState] = useState<{
    booking: CreateManualBookingResponse;
    date: string;
  } | null>(null);

  const pitchesQuery = useOwnerPitches(currentVenue?.id);
  const bookingsQuery = useOwnerBookings(currentVenue?.id, selectedDate);
  const openingHoursQuery = useOwnerOpeningHours(currentVenue?.id);
  const priceRulesQuery = useOwnerPriceRules(currentVenue?.id);

  const bookings = bookingsQuery.data ?? [];
  const pitches = pitchesQuery.data ?? [];
  const openingHours = openingHoursQuery.data ?? [];
  const priceRules = priceRulesQuery.data ?? [];
  const activePitches = useMemo(() => pitches.filter((p) => p.active), [pitches]);

  const timeZone = currentVenue?.timezone ?? 'Asia/Ho_Chi_Minh';
  const stepMin =
    currentVenue?.slotStepMin === 15 || currentVenue?.slotStepMin === 60
      ? currentVenue.slotStepMin
      : 30;

  const selectedWeekday = useMemo(() => getIsoWeekdayFromDateStr(selectedDate), [selectedDate]);
  const dayOpening = useMemo(
    () => openingHours.find((item) => item.weekday === selectedWeekday) ?? null,
    [openingHours, selectedWeekday],
  );
  const isClosedDay =
    Boolean(openingHoursQuery.data) && (!dayOpening || dayOpening.closed || !dayOpening.openTime || !dayOpening.closeTime);

  const { openMin, closeMin, gridStartMin, totalSlots } = useMemo(() => {
    const oMin =
      dayOpening && !dayOpening.closed && dayOpening.openTime
        ? timeHmToMinutes(dayOpening.openTime)
        : DEFAULT_START_MIN;
    const cMin =
      dayOpening && !dayOpening.closed && dayOpening.closeTime
        ? dayOpening.closeTime === '24:00'
          ? END_OF_DAY_MIN
          : timeHmToMinutes(dayOpening.closeTime)
        : END_OF_DAY_MIN;

    let earliestBookingMin = DEFAULT_START_MIN;
    for (const b of bookings) {
      const hm = getZonedHm(b.startAt, timeZone);
      if (hm.dateStr === selectedDate) {
        earliestBookingMin = Math.min(earliestBookingMin, hm.hour * 60 + hm.minute);
      }
    }

    const rawStart = Math.min(DEFAULT_START_MIN, oMin, earliestBookingMin);
    const alignedStart = Math.max(0, Math.floor(rawStart / stepMin) * stepMin);
    const slots = Math.max(1, Math.floor((END_OF_DAY_MIN - alignedStart) / stepMin));
    return { openMin: oMin, closeMin: cMin, gridStartMin: alignedStart, totalSlots: slots };
  }, [dayOpening, bookings, timeZone, selectedDate, stepMin]);

  const peakRulesForDay = useMemo(
    () =>
      priceRules.filter(
        (rule) => rule.weekdays.includes(selectedWeekday) && isPeakPriceLabel(rule.label),
      ),
    [priceRules, selectedWeekday],
  );

  const isSlotMinutePeak = (slotStartMin: number): boolean => {
    const slotEndMin = slotStartMin + stepMin;
    return peakRulesForDay.some((rule) => {
      const ruleStart = timeHmToMinutes(rule.startTime);
      const ruleEnd = rule.endTime === '24:00' ? END_OF_DAY_MIN : timeHmToMinutes(rule.endTime);
      return slotStartMin < ruleEnd && ruleStart < slotEndMin;
    });
  };

  const { startCellMap, occupiedCells } = useMemo(
    () =>
      buildPitchGridMap(pitches, bookings, timeZone, selectedDate, gridStartMin, stepMin, totalSlots),
    [pitches, bookings, timeZone, selectedDate, gridStartMin, stepMin, totalSlots],
  );

  const activeBookingForDrawer = useMemo(() => {
    if (!selectedBookingState) return null;
    return bookings.find((b) => b.id === selectedBookingState.id) ?? selectedBookingState.fallback;
  }, [bookings, selectedBookingState]);

  if (!currentVenue) {
    return null;
  }

  const nowMs = Date.now();
  const displayYear = selectedDate.slice(0, 4);

  const openManualBookingModal = (pitchId?: number, startTime?: string) => {
    setManualModalState({
      open: true,
      pitchId,
      date: selectedDate,
      startTime,
    });
  };

  const handleManualBookingCreated = (response: CreateManualBookingResponse, bookingDate: string) => {
    setManualModalState((prev) => ({ ...prev, open: false }));
    showToast('Đã tạo lịch đặt sân thành công', 'success');
    if (bookingDate && bookingDate !== selectedDate) {
      setSelectedDate(bookingDate);
    }
    setCreatedLinkState({ booking: response, date: bookingDate });
  };

  const unseenInDayCount = bookings.filter((b) => !(b.seen ?? b.seenByOwner)).length;

  return (
    <div className="space-y-5">
      {/* Toolbar */}
      <section className="flex flex-col gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-xs xl:flex-row xl:items-center xl:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <h2 className="truncate text-lg font-bold text-slate-900">
              {formatVnWeekdayDate(selectedDate)}/{displayYear}
            </h2>
            {unseenInDayCount > 0 && (
              <span className="inline-flex items-center gap-1.5 rounded-full border border-peak-500/40 bg-peak-100 px-2.5 py-0.5 text-xs font-semibold text-peak-800 tabular-nums">
                <span aria-hidden="true" className="h-2 w-2 rounded-full bg-peak-500" />
                {unseenInDayCount} chưa xem trong ngày
              </span>
            )}
          </div>
          <p className="mt-0.5 text-xs text-slate-500">
            {currentVenue.name} · Bước {stepMin} phút · Tự cập nhật mỗi 30 giây
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              aria-label="Ngày trước"
              onClick={() => setSelectedDate((d) => shiftDateString(d, -1))}
              className="inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-lg border border-slate-300 bg-white text-slate-700 transition hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
            >
              <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <path strokeLinecap="round" strokeLinejoin="round" d="M15 18l-6-6 6-6" />
              </svg>
            </button>
            <input
              type="date"
              aria-label="Chọn ngày xem lịch"
              value={selectedDate}
              onChange={(e) => e.target.value && setSelectedDate(e.target.value)}
              className="min-h-[44px] rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-900 focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none"
            />
            <button
              type="button"
              aria-label="Ngày sau"
              onClick={() => setSelectedDate((d) => shiftDateString(d, 1))}
              className="inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-lg border border-slate-300 bg-white text-slate-700 transition hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
            >
              <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <path strokeLinecap="round" strokeLinejoin="round" d="M9 18l6-6-6-6" />
              </svg>
            </button>
          </div>

          <button
            type="button"
            onClick={() => setSelectedDate(today)}
            className="inline-flex min-h-[44px] items-center justify-center rounded-lg border border-turf-200 bg-turf-50 px-3.5 py-2 text-sm font-semibold text-turf-800 transition hover:bg-turf-100 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
          >
            Hôm nay
          </button>

          <Button
            type="button"
            disabled={activePitches.length === 0}
            onClick={() => openManualBookingModal()}
            className="shrink-0"
          >
            <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4">
              <path strokeLinecap="round" d="M12 5v14M5 12h14" />
            </svg>
            <span>Thêm lịch</span>
          </Button>
        </div>
      </section>

      {/* Legend */}
      <div className="flex flex-wrap items-center gap-2.5 text-xs text-slate-600">
        <span className="font-semibold text-slate-700">Chú thích:</span>
        <StatusBadge status="CONFIRMED" />
        <StatusBadge status="COMPLETED" />
        <StatusBadge status="NO_SHOW" />
        <StatusBadge status="CANCELLED" />
        <span className="inline-flex items-center gap-1.5 rounded-full border border-peak-500/40 bg-peak-100 px-2.5 py-0.5 text-xs font-semibold text-peak-800">
          <span aria-hidden="true" className="h-2 w-2 rounded-full bg-peak-500" />
          Mới chưa xem
        </span>
      </div>

      {/* Closed Day Banner */}
      {isClosedDay && (
        <div
          role="status"
          className="rounded-xl border border-peak-500/40 bg-peak-100/70 px-4 py-3 text-sm font-medium text-peak-800"
        >
          Sân nghỉ vào {formatVnWeekdayDate(selectedDate)} theo cấu hình Giờ mở cửa.
        </div>
      )}

      {/* Grid & Bookings List */}
      {bookingsQuery.isLoading || pitchesQuery.isLoading ? (
        <LoadingSpinner label="Đang tải lịch đặt sân..." />
      ) : bookingsQuery.isError ? (
        <ErrorBanner
          title="Không thể tải danh sách lượt đặt"
          message={extractApiErrorMessage(bookingsQuery.error)}
          onRetry={() => bookingsQuery.refetch()}
        />
      ) : pitches.length === 0 ? (
        <VenueOnboardingCard venueId={currentVenue.id} venueName={currentVenue.name} />
      ) : (
        <>
          {pitches.length > 1 && (
            <p className="text-xs text-slate-500 sm:hidden">
              Vuốt ngang để xem thêm các cột sân. Bấm vào ô trống để thêm lịch nhanh.
            </p>
          )}

          <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-xs">
            <table className="w-full min-w-[420px] border-collapse text-left text-xs">
              <thead>
                <tr className="bg-turf-50 text-turf-950">
                  <th className="sticky left-0 z-20 w-[68px] border-b border-r border-slate-200 bg-turf-50 px-2.5 py-3 text-center font-bold sm:w-20 sm:px-3">
                    Giờ
                  </th>
                  {pitches.map((pitch) => (
                    <th
                      key={pitch.id}
                      className="min-w-[164px] border-b border-r border-slate-200 px-3 py-3 last:border-r-0 sm:min-w-[200px]"
                    >
                      <div className="font-bold text-slate-900">{pitch.name}</div>
                      <div className="text-[11px] font-medium text-turf-800">
                        {formatPitchType(pitch.type)}
                        {!pitch.active && ' · Tạm ngưng'}
                      </div>
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {Array.from({ length: totalSlots }, (_, slotIndex) => {
                  const slotStartMin = gridStartMin + slotIndex * stepMin;
                  const timeLabel = minutesToHm(slotStartMin);
                  const isHourRow = slotStartMin % 60 === 0;
                  const isPeakRow = isSlotMinutePeak(slotStartMin);
                  const isWithinOpeningHours =
                    !isClosedDay && slotStartMin >= openMin && slotStartMin + stepMin <= closeMin;
                  const cellEndMs =
                    Date.parse(vnDateTimeLocalToIso(`${selectedDate}T${timeLabel}`)) + stepMin * 60_000;
                  const canQuickBookSlot = isWithinOpeningHours && cellEndMs > nowMs;

                  return (
                    <tr
                      key={slotIndex}
                      className={
                        isHourRow ? 'border-t border-slate-200' : 'border-t border-slate-100'
                      }
                    >
                      <td
                        className={`sticky left-0 z-10 h-11 border-r border-slate-200 px-2 py-1 text-center font-mono text-[11px] font-semibold tabular-nums sm:h-10 sm:px-3 ${
                          isPeakRow
                            ? 'bg-peak-100/70 text-peak-800'
                            : 'bg-white text-slate-500'
                        }`}
                      >
                        {timeLabel}
                      </td>
                      {pitches.map((pitch) => {
                        const key = `${pitch.id}-${slotIndex}`;
                        const placed = startCellMap.get(key);
                        if (placed) {
                          const b = placed.booking;
                          const isSeen = b.seen ?? b.seenByOwner;
                          const isCancelled = b.status === 'CANCELLED';
                          const displayTitle = b.teamName || b.customerName;

                          return (
                            <td
                              key={pitch.id}
                              rowSpan={placed.rowSpan}
                              className="border-r border-slate-200 p-1 align-top last:border-r-0"
                            >
                              <button
                                type="button"
                                onClick={() => setSelectedBookingState({ id: b.id, fallback: b })}
                                aria-label={`Xem chi tiết lượt đặt ${displayTitle} lúc ${placed.startLabel} đến ${placed.endLabel} tại ${pitch.name}${!isSeen ? ', mới chưa xem' : ''}`}
                                className={`relative flex h-full min-h-[44px] w-full flex-col justify-between rounded-lg border-l-4 p-2 text-left transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${CARD_STYLE[b.status]} ${
                                  !isSeen ? 'ring-1 ring-peak-500/60' : ''
                                }`}
                              >
                                {!isSeen && (
                                  <span
                                    aria-hidden="true"
                                    title="Lượt đặt mới chưa xem"
                                    className="absolute top-1.5 right-1.5 h-2.5 w-2.5 rounded-full bg-peak-500 ring-2 ring-white"
                                  />
                                )}
                                <div className={!isSeen ? 'pr-3.5' : ''}>
                                  <p
                                    className={`truncate font-bold leading-snug ${
                                      isCancelled ? 'line-through' : ''
                                    }`}
                                  >
                                    {displayTitle}
                                  </p>
                                  <p
                                    className={`mt-0.5 text-[11px] font-semibold tabular-nums opacity-90 ${
                                      isCancelled ? 'line-through' : ''
                                    }`}
                                  >
                                    {placed.startLabel} – {placed.endLabel}
                                  </p>
                                  {b.teamName && (
                                    <p className="truncate text-[11px] opacity-80">
                                      {b.customerName}
                                    </p>
                                  )}
                                  <p className="text-[11px] tabular-nums opacity-75">
                                    {formatMaskedPhone(b.phone)}
                                  </p>
                                </div>
                                <div className="mt-1.5 flex items-center justify-between gap-1">
                                  <span className="font-bold tabular-nums">{formatVnd(b.price)}</span>
                                </div>
                              </button>
                            </td>
                          );
                        }

                        if (occupiedCells.has(key)) {
                          return null;
                        }

                        const canClickEmpty = pitch.active && canQuickBookSlot;

                        return (
                          <td
                            key={pitch.id}
                            className={`h-11 border-r border-slate-100 p-0.5 last:border-r-0 sm:h-10 ${
                              !isWithinOpeningHours || !pitch.active
                                ? 'bg-slate-50/80'
                                : isPeakRow
                                  ? 'bg-peak-100/20'
                                  : 'bg-white'
                            }`}
                          >
                            {canClickEmpty && (
                              <button
                                type="button"
                                onClick={() => openManualBookingModal(pitch.id, timeLabel)}
                                aria-label={`Thêm lịch ${pitch.name} lúc ${timeLabel}`}
                                className="group flex h-full min-h-[40px] w-full items-center justify-center rounded-md text-transparent transition hover:bg-turf-50 hover:text-turf-700 focus-visible:bg-turf-50 focus-visible:text-turf-700 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none sm:min-h-[36px]"
                              >
                                <span className="text-xs font-semibold text-slate-300 group-hover:text-turf-700 sm:hidden">
                                  +
                                </span>
                                <span className="hidden text-[11px] font-semibold sm:inline">
                                  + Đặt lịch
                                </span>
                              </button>
                            )}
                          </td>
                        );
                      })}
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* Clickable Daily List (ensures cancelled bookings sharing a slot remain reachable) */}
          <section className="space-y-3">
            <h3 className="text-base font-bold text-slate-900">
              Danh sách lượt đặt trong ngày ({bookings.length})
            </h3>
            {bookings.length === 0 ? (
              <EmptyState
                title="Chưa có lượt đặt nào trong ngày này"
                description="Bấm vào một ô trống trên lưới hoặc nút Thêm lịch để tạo lượt đặt thủ công."
              />
            ) : (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {bookings.map((b) => {
                  const { startLabel, endLabel } = resolveBookingTimes(b, timeZone, selectedDate);
                  const isSeen = b.seen ?? b.seenByOwner;
                  const isCancelled = b.status === 'CANCELLED';

                  return (
                    <button
                      key={b.id}
                      type="button"
                      onClick={() => setSelectedBookingState({ id: b.id, fallback: b })}
                      className={`relative rounded-xl border bg-white p-4 text-left shadow-xs transition hover:border-turf-500 hover:shadow-sm focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                        !isSeen ? 'border-peak-500/60 ring-1 ring-peak-500/30' : 'border-slate-200'
                      }`}
                    >
                      {!isSeen && (
                        <span
                          aria-hidden="true"
                          title="Lượt đặt mới chưa xem"
                          className="absolute top-3 right-3 h-2.5 w-2.5 rounded-full bg-peak-500"
                        />
                      )}
                      <div className="flex items-start justify-between gap-2 pr-4">
                        <div className="min-w-0">
                          <p
                            className={`truncate font-bold text-slate-900 ${
                              isCancelled ? 'line-through text-slate-500' : ''
                            }`}
                          >
                            {b.teamName || b.customerName}
                          </p>
                          <p className="mt-0.5 text-xs text-slate-500 tabular-nums">
                            {b.customerName} · {formatMaskedPhone(b.phone)}
                          </p>
                        </div>
                      </div>
                      <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-2.5 text-xs">
                        <span
                          className={`font-medium text-slate-700 tabular-nums ${
                            isCancelled ? 'line-through text-slate-400' : ''
                          }`}
                        >
                          {b.pitchName} · {startLabel}–{endLabel}
                        </span>
                        <span className="font-bold text-turf-800 tabular-nums">
                          {formatVnd(b.price)}
                        </span>
                      </div>
                      <div className="mt-2 flex items-center justify-between gap-2">
                        <StatusBadge status={b.status} />
                        <span className="text-[11px] font-medium text-slate-500">
                          Nguồn: {formatBookingSource(b.source)}
                        </span>
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </section>
        </>
      )}

      {/* B3: Booking Detail Drawer / Mobile Bottom Sheet */}
      <BookingDetailDrawer
        booking={activeBookingForDrawer}
        venueId={currentVenue.id}
        venueSlug={currentVenue.slug}
        date={selectedDate}
        onClose={() => setSelectedBookingState(null)}
        onUpdated={(updated) => setSelectedBookingState({ id: updated.id, fallback: updated })}
      />

      {/* B4: Manual Booking Modal (no recurring toggle — T21 later) */}
      <ManualBookingModal
        open={manualModalState.open}
        venue={currentVenue}
        pitches={pitches}
        openingHours={openingHours}
        initialPitchId={manualModalState.pitchId}
        initialDate={manualModalState.date}
        initialStartTime={manualModalState.startTime}
        onClose={() => setManualModalState((prev) => ({ ...prev, open: false }))}
        onCreated={handleManualBookingCreated}
      />

      {/* Post-creation share link modal */}
      <ManualBookingLinkModal
        booking={createdLinkState?.booking ?? null}
        bookingDate={createdLinkState?.date ?? selectedDate}
        onClose={() => setCreatedLinkState(null)}
      />
    </div>
  );
}
