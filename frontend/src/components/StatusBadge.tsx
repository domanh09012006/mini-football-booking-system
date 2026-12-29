import type { BookingStatus } from '../types/api';
import { formatBookingStatus } from '../utils/format';

const STATUS_STYLE: Record<BookingStatus, string> = {
  CONFIRMED: 'border-turf-200 bg-turf-100 text-turf-800',
  COMPLETED: 'border-slate-300 bg-slate-200 text-slate-700',
  CANCELLED: 'border-slate-300 bg-slate-100 text-slate-500 line-through',
  NO_SHOW: 'border-red-300 bg-red-100 text-red-800',
};

export function StatusBadge({ status }: { status: BookingStatus }) {
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${STATUS_STYLE[status]}`}
    >
      {formatBookingStatus(status)}
    </span>
  );
}
