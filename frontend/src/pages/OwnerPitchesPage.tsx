import { useState } from 'react';
import { extractApiErrorMessage } from '../api/client';
import { EmptyState } from '../components/EmptyState';
import { ErrorBanner } from '../components/ErrorBanner';
import { LoadingSpinner } from '../components/LoadingSpinner';
import { useOwnerVenues } from '../hooks/useOwnerData';
import { formatPitchType, formatTimeHm, formatWeekdayFull } from '../utils/format';

export function OwnerPitchesPage() {
  const [selectedVenueId, setSelectedVenueId] = useState<number | undefined>(undefined);
  const venuesQuery = useOwnerVenues();
  const venues = venuesQuery.data ?? [];
  const activeVenue = venues.find((v) => v.id === selectedVenueId) ?? venues[0];

  const pitches = activeVenue?.pitches ?? [];
  const openingHours = activeVenue?.openingHours ?? [];

  if (venuesQuery.isLoading) {
    return <LoadingSpinner label="Đang tải danh sách sân..." />;
  }

  if (venuesQuery.isError) {
    return (
      <ErrorBanner
        title="Không thể tải danh sách sân"
        message={extractApiErrorMessage(venuesQuery.error)}
        onRetry={() => venuesQuery.refetch()}
      />
    );
  }

  if (!activeVenue) {
    return (
      <EmptyState
        title="Chưa có cụm sân"
        description="Tài khoản chủ sân này chưa có cụm sân để hiển thị danh sách sân."
      />
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-bold text-slate-900">Danh sách sân — {activeVenue.name}</h2>
          <p className="text-sm text-slate-600">Chế độ chỉ đọc (sẽ bổ sung thêm/sửa/xoá ở giai đoạn quản trị cụm sân).</p>
        </div>
        {venues.length > 1 && (
          <select
            value={activeVenue.id}
            onChange={(e) => setSelectedVenueId(Number(e.target.value))}
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-800"
          >
            {venues.map((v) => (
              <option key={v.id} value={v.id}>
                {v.name}
              </option>
            ))}
          </select>
        )}
      </div>

      {pitches.length === 0 ? (
        <EmptyState title="Chưa có sân bóng nào" description="Cụm sân hiện chưa có sân nào được khai báo." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-xs">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-turf-50 text-xs font-semibold uppercase tracking-wide text-turf-900">
              <tr>
                <th className="px-4 py-3">ID</th>
                <th className="px-4 py-3">Tên sân</th>
                <th className="px-4 py-3">Loại sân</th>
                <th className="px-4 py-3">Trạng thái</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {pitches.map((pitch) => (
                <tr key={pitch.id} className="hover:bg-slate-50/70">
                  <td className="px-4 py-3 font-mono text-xs text-slate-500">#{pitch.id}</td>
                  <td className="px-4 py-3 font-semibold text-slate-900">{pitch.name}</td>
                  <td className="px-4 py-3 text-slate-700">{formatPitchType(pitch.type)}</td>
                  <td className="px-4 py-3">
                    <span
                      className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                        pitch.active ? 'bg-turf-100 text-turf-800' : 'bg-slate-200 text-slate-700'
                      }`}
                    >
                      {pitch.active ? 'Đang hoạt động' : 'Tạm ngưng'}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
        <h3 className="text-base font-bold text-slate-900">Giờ mở cửa cụm sân</h3>
        {openingHours.length === 0 ? (
          <p className="mt-2 text-sm text-slate-500">Chưa có cấu hình giờ mở cửa.</p>
        ) : (
          <div className="mt-3 grid grid-cols-1 gap-2 sm:grid-cols-2 lg:grid-cols-4">
            {openingHours.map((oh) => (
              <div key={oh.weekday} className="flex items-center justify-between rounded-xl bg-slate-50 px-3 py-2 text-sm">
                <span className="font-medium text-slate-700">{formatWeekdayFull(oh.weekday)}</span>
                <span className="font-mono text-xs font-semibold text-turf-800">
                  {formatTimeHm(oh.openTime)} – {formatTimeHm(oh.closeTime, true)}
                </span>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
