export const PHONE_INVALID_MESSAGE = 'Số điện thoại không hợp lệ (10 số, bắt đầu bằng 0)';

const SEPARATOR_PATTERN = /[\s.\-()]/g;
const VIETNAM_LOCAL_PATTERN = /^0\d{9}$/;

/**
 * Strips decorative characters and converts leading +84/84 prefix to 0.
 */
export function normalizePhone(raw: string): string {
  const cleaned = raw.replace(SEPARATOR_PATTERN, '');
  if (cleaned.startsWith('+84')) {
    return `0${cleaned.slice(3)}`;
  }
  if (cleaned.startsWith('84')) {
    return `0${cleaned.slice(2)}`;
  }
  return cleaned;
}

export function isValidVietnamPhone(raw: string): boolean {
  return VIETNAM_LOCAL_PATTERN.test(normalizePhone(raw));
}

export function formatPhoneDisplay(phone: string | null | undefined): string {
  if (!phone) return '';
  const normalized = normalizePhone(phone);
  if (VIETNAM_LOCAL_PATTERN.test(normalized)) {
    return `${normalized.slice(0, 4)} ${normalized.slice(4, 7)} ${normalized.slice(7)}`;
  }
  return phone;
}

/**
 * Formats a phone number with the last 3 digits masked for the schedule grid (e.g. "0901 234 ***").
 */
export function formatMaskedPhone(phone: string | null | undefined): string {
  if (!phone) return '';
  const normalized = normalizePhone(phone);
  if (VIETNAM_LOCAL_PATTERN.test(normalized)) {
    return `${normalized.slice(0, 4)} ${normalized.slice(4, 7)} ***`;
  }
  return phone;
}
