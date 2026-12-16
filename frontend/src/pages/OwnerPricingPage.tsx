import { extractApiErrorMessage } from '../api/client';
import { ErrorBanner } from '../components/ErrorBanner';
import { LoadingSpinner } from '../components/LoadingSpinner';
import { PriceRulesTable } from '../components/PriceRulesTable';
import { useCurrentVenue } from '../hooks/useCurrentVenue';
import { usePublicVenue } from '../hooks/usePublicVenue';

export function OwnerPricingPage() {
  const { currentVenue } = useCurrentVenue();
  const detailQuery = usePublicVenue(currentVenue?.slug);

  if (!currentVenue) {
    return null;
  }

  if (detailQuery.isLoading) {
    return <LoadingSpinner label="Đang tải bảng giá..." />;
  }

  if (detailQuery.isError) {
    return (
      <ErrorBanner
        title="Không thể tải bảng giá"
        message={extractApiErrorMessage(detailQuery.error)}
        onRetry={() => detailQuery.refetch()}
      />
    );
  }

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-lg font-bold text-slate-900">Bảng giá — {currentVenue.name}</h2>
        <p className="text-sm text-slate-600">Chế độ chỉ đọc (sẽ bổ sung tạo/chỉnh sửa bảng giá ở giai đoạn tiếp theo).</p>
      </div>

      <PriceRulesTable rules={detailQuery.data?.priceRules ?? []} />
    </div>
  );
}
