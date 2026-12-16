import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { LoadingSpinner } from './LoadingSpinner';
import { useAuth } from '../hooks/useAuth';

export function ProtectedRoute() {
  const { isAuthenticated, isInitializing } = useAuth();
  const location = useLocation();

  if (isInitializing) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-50 p-4">
        <LoadingSpinner label="Đang xác thực phiên đăng nhập..." />
      </div>
    );
  }

  if (!isAuthenticated) {
    const targetPath = `${location.pathname}${location.search}`;
    return <Navigate to="/login" replace state={{ from: targetPath }} />;
  }

  return <Outlet />;
}
