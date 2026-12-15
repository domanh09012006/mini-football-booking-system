import type { BookingStatus } from '../types/api';
import { formatBookingStatus } from '../utils/format';

const STATUS_STYLE: Record<BookingStatus, string> = {
  CONFIRMED: 'border-turf-300 bg-turf-100 text-turf-900',
  COMPLETED: 'border-sky-300 bg-sky-100 text-sky-900',
  CANCELLED: 'border-rose-200 bg-rose-50 text-rose-700 line-through',
  NO_SHOW: 'border-amber-300 bg-amber-100 text-amber-900',
};

export function StatusBadge({ status }: { status: BookingStatus }) {
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2 py-0.5 text-xs font-semibold ${STATUS_STYLE[status]}`}
    >
      {formatBookingStatus(status)}
    </span>
  );
}
