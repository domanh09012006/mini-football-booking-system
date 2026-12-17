import type { BookingSource, BookingStatus, PitchType } from '../types/api';

const WEEKDAY_SHORT: Record<number, string> = {
  1: 'T2',
  2: 'T3',
  3: 'T4',
  4: 'T5',
  5: 'T6',
  6: 'T7',
  7: 'CN',
};

const WEEKDAY_FULL: Record<number, string> = {
  1: 'Thứ 2',
  2: 'Thứ 3',
  3: 'Thứ 4',
  4: 'Thứ 5',
  5: 'Thứ 6',
  6: 'Thứ 7',
  7: 'Chủ nhật',
};

const PITCH_TYPE_LABEL: Record<PitchType, string> = {
  FIVE: 'Sân 5',
  SEVEN: 'Sân 7',
  ELEVEN: 'Sân 11',
};

const STATUS_LABEL: Record<BookingStatus, string> = {
  CONFIRMED: 'Đã xác nhận',
  COMPLETED: 'Đã đá',
  CANCELLED: 'Đã huỷ',
  NO_SHOW: 'Bùng sân',
};

const SOURCE_LABEL: Record<BookingSource, string> = {
  ONLINE: 'Đặt online',
  PHONE: 'Qua điện thoại',
  AI: 'Trợ lý AI',
};

export function formatVnd(amount: number): string {
  return `${new Intl.NumberFormat('vi-VN').format(amount)}đ`;
}

export function formatTimeHm(raw: string, isEndOfDay = false): string {
  if (!raw) return '';
  if (isEndOfDay && (raw.startsWith('00:00') || raw.startsWith('23:59') || raw.startsWith('24:00'))) {
    return '24:00';
  }
  return raw.slice(0, 5);
}

export function formatWeekdays(weekdays: number[]): string {
  const sorted = [...weekdays].sort((a, b) => a - b);
  if (sorted.length === 7) return 'Cả tuần';
  if (sorted.length === 5 && sorted.every((d, i) => d === i + 1)) return 'Thứ 2 – Thứ 6';
  if (sorted.length === 2 && sorted[0] === 6 && sorted[1] === 7) return 'Thứ 7 – Chủ nhật';
  return sorted.map((d) => WEEKDAY_SHORT[d] ?? `T${d}`).join(', ');
}

export function formatWeekdayShort(weekday: number): string {
  return WEEKDAY_SHORT[weekday] ?? `T${weekday}`;
}

export function formatWeekdayFull(weekday: number): string {
  return WEEKDAY_FULL[weekday] ?? `Thứ ${weekday}`;
}

export function formatPitchType(type: PitchType): string {
  return PITCH_TYPE_LABEL[type] ?? type;
}

export function formatBookingStatus(status: BookingStatus): string {
  return STATUS_LABEL[status] ?? status;
}

export function formatBookingSource(source: BookingSource): string {
  return SOURCE_LABEL[source] ?? source;
}

export function getLocalDateString(offsetDays = 0): string {
  const now = new Date();
  now.setDate(now.getDate() + offsetDays);
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function shiftDateString(dateStr: string, offsetDays: number): string {
  const [y, m, d] = dateStr.split('-').map(Number);
  const dt = new Date(Date.UTC(y, m - 1, d + offsetDays));
  return dt.toISOString().slice(0, 10);
}

export function formatDisplayDate(dateStr: string): string {
  const [y, m, d] = dateStr.split('-');
  if (!y || !m || !d) return dateStr;
  return `${d}/${m}/${y}`;
}

/**
 * Extracts hours and minutes of an ISO-8601 instant in the target IANA timezone.
 */
export function getZonedHm(isoString: string, timeZone: string): { hour: number; minute: number; hm: string; dateStr: string } {
  const date = new Date(isoString);
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).formatToParts(date);

  const map = Object.fromEntries(parts.map((p) => [p.type, p.value]));
  const hourNum = Number(map.hour) === 24 ? 0 : Number(map.hour);
  const minuteNum = Number(map.minute);
  const hh = String(hourNum).padStart(2, '0');
  const mm = String(minuteNum).padStart(2, '0');
  return {
    hour: hourNum,
    minute: minuteNum,
    hm: `${hh}:${mm}`,
    dateStr: `${map.year}-${map.month}-${map.day}`,
  };
}
