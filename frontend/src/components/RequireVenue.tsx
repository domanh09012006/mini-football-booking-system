import { Navigate, Outlet } from 'react-router-dom';
import { extractApiErrorMessage } from '../api/client';
import { useCurrentVenue } from '../hooks/useCurrentVenue';
import { ErrorBanner } from './ErrorBanner';
import { LoadingSpinner } from './LoadingSpinner';

/**
 * Ensures the owner has at least one venue before accessing venue-scoped pages.
 * Redirects to /owner/venues/new when the owner has no venues yet.
 */
export function RequireVenue() {
  const { venues, isLoading, isError, error, refetch } = useCurrentVenue();

  if (isLoading) {
    return <LoadingSpinner label="Đang tải thông tin cụm sân..." />;
  }

  if (isError) {
    return (
      <ErrorBanner
        title="Không thể tải danh sách cụm sân"
        message={extractApiErrorMessage(error)}
        onRetry={refetch}
      />
    );
  }

  if (venues.length === 0) {
    return <Navigate to="/owner/venues/new" replace />;
  }

  return <Outlet />;
}
