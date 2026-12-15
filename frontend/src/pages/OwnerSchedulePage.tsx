import { useMemo, useState } from 'react';
import { extractApiErrorMessage } from '../api/client';
import { EmptyState } from '../components/EmptyState';
import { ErrorBanner } from '../components/ErrorBanner';
import { LoadingSpinner } from '../components/LoadingSpinner';
import { StatusBadge } from '../components/StatusBadge';
import { useOwnerBookings, useOwnerVenues } from '../hooks/useOwnerData';
import type { BookingStatus, OwnerBookingDto, PitchDto } from '../types/api';
import {
  formatBookingSource,
  formatDisplayDate,
  formatPitchType,
  formatVnd,
  getLocalDateString,
  getZonedHm,
  shiftDateString,
} from '../utils/format';

const START_HOUR = 6;
const END_HOUR = 24;
const TOTAL_SLOTS = (END_HOUR - START_HOUR) * 2; // 36 slots of 30 minutes (06:00..23:30)

interface PlacedBooking {
  booking: OwnerBookingDto;
  startSlot: number;
  rowSpan: number;
  startLabel: string;
  endLabel: string;
}

const CARD_STYLE: Record<BookingStatus, string> = {
  CONFIRMED: 'border-turf-500 bg-turf-100/90 text-turf-950',
  COMPLETED: 'border-sky-400 bg-sky-50 text-sky-950',
  CANCELLED: 'border-rose-300 bg-rose-50/80 text-rose-800 opacity-75',
  NO_SHOW: 'border-amber-400 bg-amber-50 text-amber-950',
};

function slotIndexToLabel(slotIndex: number): string {
  const totalMinutes = START_HOUR * 60 + slotIndex * 30;
  const hh = Math.floor(totalMinutes / 60);
  const mm = totalMinutes % 60;
  return `${String(hh).padStart(2, '0')}:${String(mm).padStart(2, '0')}`;
}

function toGridSlotIndex(isoString: string, timeZone: string, selectedDate: string, isEnd: boolean): number {
  const { hour, minute, dateStr } = getZonedHm(isoString, timeZone);
  if (dateStr < selectedDate) return 0;
  if (dateStr > selectedDate) return TOTAL_SLOTS;
  const minsFromStart = (hour - START_HOUR) * 60 + minute;
  const slot = isEnd ? Math.ceil(minsFromStart / 30) : Math.floor(minsFromStart / 30);
  return Math.max(0, Math.min(TOTAL_SLOTS, slot));
}

function buildPitchGridMap(pitches: PitchDto[], bookings: OwnerBookingDto[], timeZone: string, selectedDate: string) {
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
      const startSlot = toGridSlotIndex(booking.startAt, timeZone, selectedDate, false);
      const endSlot = toGridSlotIndex(booking.endAt, timeZone, selectedDate, true);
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

      const startHm = getZonedHm(booking.startAt, timeZone);
      const endHm = getZonedHm(booking.endAt, timeZone);
      const endLabel = endHm.dateStr > selectedDate && endHm.hm === '00:00' ? '24:00' : endHm.hm;

      startCellMap.set(`${pitch.id}-${startSlot}`, {
        booking,
        startSlot,
        rowSpan,
        startLabel: startHm.hm,
        endLabel,
      });
    }
  }

  return { startCellMap, occupiedCells };
}

export function OwnerSchedulePage() {
  const today = useMemo(() => getLocalDateString(0), []);
  const [selectedDate, setSelectedDate] = useState(today);
  const [selectedVenueId, setSelectedVenueId] = useState<number | undefined>(undefined);

  const venuesQuery = useOwnerVenues();
  const venues = venuesQuery.data ?? [];
  const activeVenue = venues.find((v) => v.id === selectedVenueId) ?? venues[0];

  const bookingsQuery = useOwnerBookings(activeVenue?.id, selectedDate);
  const bookings = bookingsQuery.data ?? [];
  const pitches = activeVenue?.pitches ?? [];
  const timeZone = activeVenue?.timezone ?? 'Asia/Ho_Chi_Minh';

  const { startCellMap, occupiedCells } = useMemo(
    () => buildPitchGridMap(pitches, bookings, timeZone, selectedDate),
    [pitches, bookings, timeZone, selectedDate],
  );

  if (venuesQuery.isLoading) {
    return <LoadingSpinner label="Đang tải danh sách cụm sân..." />;
  }

  if (venuesQuery.isError) {
    return (
      <ErrorBanner
        title="Không thể tải dữ liệu chủ sân"
        message={extractApiErrorMessage(venuesQuery.error)}
        onRetry={() => venuesQuery.refetch()}
      />
    );
  }

  if (!activeVenue) {
    return (
      <EmptyState
        title="Bạn chưa có cụm sân nào"
        description="Tài khoản chủ sân này chưa liên kết cụm sân nào trong hệ thống."
      />
    );
  }

  return (
    <div className="space-y-6">
      {/* Toolbar */}
      <section className="flex flex-col gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-xs lg:flex-row lg:items-center lg:justify-between">
        <div className="flex flex-wrap items-center gap-3">
          <div>
            <h2 className="text-lg font-bold text-slate-900">{activeVenue.name}</h2>
            <p className="text-xs text-slate-500">
              Lịch ngày {formatDisplayDate(selectedDate)} • Múi giờ {timeZone}
            </p>
          </div>
          {venues.length > 1 && (
            <select
              value={activeVenue.id}
              onChange={(e) => setSelectedVenueId(Number(e.target.value))}
              className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium text-slate-800 focus:border-turf-600 focus:outline-none"
            >
              {venues.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.name}
                </option>
              ))}
            </select>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setSelectedDate((d) => shiftDateString(d, -1))}
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            ‹ Ngày trước
          </button>
          <button
            type="button"
            onClick={() => setSelectedDate(today)}
            className="rounded-xl border border-turf-600 bg-turf-50 px-3 py-2 text-xs font-semibold text-turf-800 hover:bg-turf-100"
          >
            Hôm nay
          </button>
          <button
            type="button"
            onClick={() => setSelectedDate((d) => shiftDateString(d, 1))}
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            Ngày sau ›
          </button>
          <input
            type="date"
            aria-label="Chọn ngày xem lịch"
            value={selectedDate}
            onChange={(e) => e.target.value && setSelectedDate(e.target.value)}
            className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-900 focus:border-turf-600 focus:outline-none"
          />
        </div>
      </section>

      {/* Legend */}
      <div className="flex flex-wrap items-center gap-3 text-xs text-slate-600">
        <span className="font-semibold text-slate-700">Trạng thái:</span>
        <StatusBadge status="CONFIRMED" />
        <StatusBadge status="COMPLETED" />
        <StatusBadge status="CANCELLED" />
        <StatusBadge status="NO_SHOW" />
      </div>

      {/* Bookings grid */}
      {bookingsQuery.isLoading ? (
        <LoadingSpinner label="Đang tải lịch đặt sân..." />
      ) : bookingsQuery.isError ? (
        <ErrorBanner
          title="Không thể tải danh sách booking"
          message={extractApiErrorMessage(bookingsQuery.error)}
          onRetry={() => bookingsQuery.refetch()}
        />
      ) : pitches.length === 0 ? (
        <EmptyState
          title="Cụm sân chưa có sân nào"
          description="Cần ít nhất một sân để hiển thị lưới lịch theo ngày."
        />
      ) : (
        <>
          <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-xs">
            <table className="min-w-[640px] w-full border-collapse text-left text-xs">
              <thead>
                <tr className="bg-turf-50 text-turf-950">
                  <th className="sticky left-0 z-10 w-24 border-b border-r border-slate-200 bg-turf-50 px-3 py-3 font-bold">
                    Giờ
                  </th>
                  {pitches.map((pitch) => (
                    <th key={pitch.id} className="min-w-[180px] border-b border-r border-slate-200 px-3 py-3 last:border-r-0">
                      <div className="font-bold text-slate-900">{pitch.name}</div>
                      <div className="text-[11px] font-medium text-turf-800">
                        {formatPitchType(pitch.type)}
                        {!pitch.active && ' • Tạm ngưng'}
                      </div>
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {Array.from({ length: TOTAL_SLOTS }, (_, slotIndex) => {
                  const timeLabel = slotIndexToLabel(slotIndex);
                  const isHourRow = slotIndex % 2 === 0;
                  return (
                    <tr key={slotIndex} className={isHourRow ? 'border-t border-slate-200' : 'border-t border-slate-100'}>
                      <td className="sticky left-0 z-10 h-9 border-r border-slate-200 bg-white px-3 py-1 font-mono text-[11px] font-semibold text-slate-500">
                        {timeLabel}
                      </td>
                      {pitches.map((pitch) => {
                        const key = `${pitch.id}-${slotIndex}`;
                        const placed = startCellMap.get(key);
                        if (placed) {
                          const b = placed.booking;
                          return (
                            <td
                              key={pitch.id}
                              rowSpan={placed.rowSpan}
                              className="border-r border-slate-200 p-1 align-top last:border-r-0"
                            >
                              <div
                                className={`flex h-full flex-col justify-between rounded-lg border-l-4 p-2 shadow-2xs ${CARD_STYLE[b.status]}`}
                              >
                                <div>
                                  <div className="flex items-center justify-between gap-1">
                                    <span className="font-bold leading-tight">{b.customerName}</span>
                                    <span className="font-mono text-[10px] font-semibold">
                                      {placed.startLabel}–{placed.endLabel}
                                    </span>
                                  </div>
                                  {b.teamName && (
                                    <p className="mt-0.5 text-[11px] font-medium opacity-90">{b.teamName}</p>
                                  )}
                                </div>
                                <div className="mt-1.5 flex flex-wrap items-center justify-between gap-1">
                                  <StatusBadge status={b.status} />
                                  <span className="font-semibold">{formatVnd(b.price)}</span>
                                </div>
                              </div>
                            </td>
                          );
                        }

                        if (occupiedCells.has(key)) {
                          return null;
                        }

                        return (
                          <td
                            key={pitch.id}
                            className="h-9 border-r border-slate-100 bg-white px-2 py-1 last:border-r-0 hover:bg-turf-50/40"
                          />
                        );
                      })}
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* Detailed daily list / empty state note */}
          <section className="space-y-3">
            <h3 className="text-base font-bold text-slate-900">
              Danh sách lượt đặt trong ngày ({bookings.length})
            </h3>
            {bookings.length === 0 ? (
              <EmptyState
                title="Chưa có lượt đặt nào trong ngày này"
                description="Hãy chọn ngày khác (ví dụ hôm nay hoặc ngày mai) để xem các lượt đặt mẫu."
              />
            ) : (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {bookings.map((b) => {
                  const startHm = getZonedHm(b.startAt, timeZone);
                  const endHm = getZonedHm(b.endAt, timeZone);
                  const endStr = endHm.dateStr > selectedDate && endHm.hm === '00:00' ? '24:00' : endHm.hm;
                  return (
                    <div key={b.id} className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs">
                      <div className="flex items-start justify-between gap-2">
                        <div>
                          <p className="font-bold text-slate-900">{b.customerName}</p>
                          <p className="text-xs text-slate-500">
                            {b.phone} {b.teamName ? `• ${b.teamName}` : ''}
                          </p>
                        </div>
                        <StatusBadge status={b.status} />
                      </div>
                      <div className="mt-3 flex items-center justify-between border-t border-slate-100 pt-2.5 text-xs">
                        <span className="font-medium text-slate-700">
                          {b.pitchName} • {startHm.hm}–{endStr}
                        </span>
                        <span className="font-bold text-turf-800">{formatVnd(b.price)}</span>
                      </div>
                      <p className="mt-1 text-[11px] text-slate-400">Nguồn: {formatBookingSource(b.source)}</p>
                    </div>
                  );
                })}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
