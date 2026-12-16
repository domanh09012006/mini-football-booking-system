import { useState } from 'react';
import { extractApiErrorMessage } from '../api/client';
import { EmptyState } from '../components/EmptyState';
import { ErrorBanner } from '../components/ErrorBanner';
import { LoadingSpinner } from '../components/LoadingSpinner';
import { PriceRulesTable } from '../components/PriceRulesTable';
import { useOwnerVenues } from '../hooks/useOwnerData';

export function OwnerPricingPage() {
  const [selectedVenueId, setSelectedVenueId] = useState<number | undefined>(undefined);
  const venuesQuery = useOwnerVenues();
  const venues = venuesQuery.data ?? [];
  const activeVenue = venues.find((v) => v.id === selectedVenueId) ?? venues[0];

  if (venuesQuery.isLoading) {
    return <LoadingSpinner label="Đang tải bảng giá..." />;
  }

  if (venuesQuery.isError) {
    return (
      <ErrorBanner
        title="Không thể tải bảng giá"
        message={extractApiErrorMessage(venuesQuery.error)}
        onRetry={() => venuesQuery.refetch()}
      />
    );
  }

  if (!activeVenue) {
    return (
      <EmptyState
        title="Chưa có cụm sân"
        description="Tài khoản chủ sân này chưa có cụm sân để hiển thị bảng giá."
      />
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-bold text-slate-900">Bảng giá — {activeVenue.name}</h2>
          <p className="text-sm text-slate-600">Chế độ chỉ đọc (sẽ bổ sung tạo/chỉnh sửa bảng giá ở giai đoạn tiếp theo).</p>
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

      <PriceRulesTable rules={activeVenue.priceRules ?? []} />
    </div>
  );
}
