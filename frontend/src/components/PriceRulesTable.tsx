import type { PriceRuleDto } from '../types/api';
import { formatPitchType, formatTimeHm, formatVnd, formatWeekdays } from '../utils/format';
import { EmptyState } from './EmptyState';

export function PriceRulesTable({ rules }: { rules: PriceRuleDto[] }) {
  if (rules.length === 0) {
    return (
      <EmptyState
        title="Chưa có bảng giá"
        description="Cụm sân chưa thiết lập quy tắc giá theo khung giờ."
      />
    );
  }

  return (
    <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-xs">
      <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
        <thead className="bg-turf-50 text-xs font-semibold uppercase tracking-wide text-turf-900">
          <tr>
            <th className="px-4 py-3">Loại sân</th>
            <th className="px-4 py-3">Ngày áp dụng</th>
            <th className="px-4 py-3">Khung giờ</th>
            <th className="px-4 py-3">Ghi chú</th>
            <th className="px-4 py-3 text-right">Giá / giờ</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-100">
          {rules.map((rule) => (
            <tr key={rule.id} className="hover:bg-slate-50/70">
              <td className="whitespace-nowrap px-4 py-3 font-medium text-slate-900">
                {formatPitchType(rule.pitchType)}
              </td>
              <td className="whitespace-nowrap px-4 py-3 text-slate-700">
                {formatWeekdays(rule.weekdays)}
              </td>
              <td className="whitespace-nowrap px-4 py-3 font-mono text-xs text-slate-700">
                {formatTimeHm(rule.startTime)} – {formatTimeHm(rule.endTime, true)}
              </td>
              <td className="px-4 py-3 text-slate-600">{rule.label || '—'}</td>
              <td className="whitespace-nowrap px-4 py-3 text-right font-semibold text-turf-800">
                {formatVnd(rule.pricePerHour)}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
