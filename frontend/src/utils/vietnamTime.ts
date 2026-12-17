export const VN_TIMEZONE = 'Asia/Ho_Chi_Minh';
export const VN_UTC_OFFSET = '+07:00';

/**
 * Generates "HH:mm" time options stepped by slotStepMin (15, 30, or 60).
 * When include2400 is true, appends "24:00" as the end-of-day boundary.
 */
export function generateTimeOptions(stepMin: number, include2400: boolean): string[] {
  const safeStep = stepMin === 15 || stepMin === 60 ? stepMin : 30;
  const maxMinutes = include2400 ? 24 * 60 : 24 * 60 - safeStep;
  const result: string[] = [];
  for (let m = 0; m <= maxMinutes; m += safeStep) {
    const hh = String(Math.floor(m / 60)).padStart(2, '0');
    const mm = String(m % 60).padStart(2, '0');
    result.push(`${hh}:${mm}`);
  }
  return result;
}

/**
 * Converts a "HH:mm" string ("00:00".."24:00") to minutes from midnight.
 */
export function timeHmToMinutes(hm: string): number {
  const [hStr, mStr] = hm.split(':');
  return Number(hStr) * 60 + Number(mStr);
}

/**
 * Interprets a datetime-local input value ("YYYY-MM-DDTHH:mm") as fixed Vietnam time (+07:00)
 * regardless of the user's browser timezone.
 */
export function vnDateTimeLocalToIso(localValue: string): string {
  const trimmed = localValue.trim();
  if (!trimmed) return '';
  // Normalize "YYYY-MM-DDTHH:mm" -> "YYYY-MM-DDTHH:mm:00+07:00"
  if (/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(trimmed)) {
    return `${trimmed}:00${VN_UTC_OFFSET}`;
  }
  if (/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}$/.test(trimmed)) {
    return `${trimmed}${VN_UTC_OFFSET}`;
  }
  return trimmed;
}

interface VnDateParts {
  year: string;
  month: string;
  day: string;
  hour: string;
  minute: string;
  weekdayLabel: string;
  dateKey: string;
}

const WEEKDAY_EN_TO_VI: Record<string, string> = {
  Mon: 'Thứ Hai',
  Tue: 'Thứ Ba',
  Wed: 'Thứ Tư',
  Thu: 'Thứ Năm',
  Fri: 'Thứ Sáu',
  Sat: 'Thứ Bảy',
  Sun: 'Chủ nhật',
};

/**
 * Formats an ISO-8601 instant into fixed Asia/Ho_Chi_Minh (+07:00) calendar parts
 * regardless of the user's browser timezone.
 */
export function getVnDateParts(isoOrDate: string | Date): VnDateParts {
  const date = typeof isoOrDate === 'string' ? new Date(isoOrDate) : isoOrDate;
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: VN_TIMEZONE,
    weekday: 'short',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).formatToParts(date);

  const map = Object.fromEntries(parts.map((p) => [p.type, p.value]));
  const hourNum = Number(map.hour) === 24 ? 0 : Number(map.hour);
  const hour = String(hourNum).padStart(2, '0');
  const minute = map.minute ?? '00';
  const year = map.year ?? '';
  const month = map.month ?? '';
  const day = map.day ?? '';

  return {
    year,
    month,
    day,
    hour,
    minute,
    weekdayLabel: WEEKDAY_EN_TO_VI[map.weekday ?? ''] ?? '',
    dateKey: `${year}-${month}-${day}`,
  };
}

/**
 * Formats a start/end ISO-8601 range in fixed Vietnam time (+07:00), e.g.:
 * - Same day: "Thứ Tư, 07/01/2026 · 12:00 đến 14:00"
 * - Multi-day: "07/01/2026 12:00 đến 08/01/2026 14:00"
 */
export function formatVnDateTimeRange(startIso: string, endIso: string): string {
  const s = getVnDateParts(startIso);
  const e = getVnDateParts(endIso);
  if (s.dateKey === e.dateKey) {
    return `${s.weekdayLabel}, ${s.day}/${s.month}/${s.year} · ${s.hour}:${s.minute} đến ${e.hour}:${e.minute}`;
  }
  return `${s.day}/${s.month}/${s.year} ${s.hour}:${s.minute} đến ${e.day}/${e.month}/${e.year} ${e.hour}:${e.minute}`;
}

/**
 * Returns today's YYYY-MM-DD string in fixed Vietnam timezone (+07:00).
 */
export function getVnTodayDateString(offsetDays = 0): string {
  const target = new Date(Date.now() + offsetDays * 24 * 60 * 60 * 1000);
  return getVnDateParts(target).dateKey;
}

/**
 * Returns a default datetime-local string ("YYYY-MM-DDTHH:00") in Vietnam timezone (+07:00).
 */
export function getVnDefaultDateTimeLocal(offsetHours = 2): string {
  const target = new Date(Date.now() + offsetHours * 60 * 60 * 1000);
  const p = getVnDateParts(target);
  return `${p.year}-${p.month}-${p.day}T${p.hour}:00`;
}

/**
 * Detects whether a pricing label refers to peak hours ("cao điểm") for amber highlight per DESIGN.md.
 */
export function isPeakPriceLabel(label: string | null | undefined): boolean {
  if (!label) return false;
  const normalized = label
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();
  return normalized.includes('cao diem');
}
