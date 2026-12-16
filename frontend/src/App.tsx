import { Navigate, Route, Routes } from 'react-router-dom';
import { OwnerLayout } from './components/OwnerLayout';
import { ProtectedRoute } from './components/ProtectedRoute';
import { ComingSoonPage } from './pages/ComingSoonPage';
import { LoginPage } from './pages/LoginPage';
import { OwnerPitchesPage } from './pages/OwnerPitchesPage';
import { OwnerPricingPage } from './pages/OwnerPricingPage';
import { OwnerSchedulePage } from './pages/OwnerSchedulePage';
import { PublicVenuePage } from './pages/PublicVenuePage';
import { RegisterPage } from './pages/RegisterPage';

export function App() {
  return (
    <Routes>
      <Route path="/" element={<Navigate to="/v/san-demo" replace />} />
      <Route path="/v/:slug" element={<PublicVenuePage />} />
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />

      <Route element={<ProtectedRoute />}>
        <Route path="/owner" element={<OwnerLayout />}>
          <Route index element={<OwnerSchedulePage />} />
          <Route path="pitches" element={<OwnerPitchesPage />} />
          <Route
            path="opening-hours"
            element={
              <ComingSoonPage
                title="Giờ mở cửa & bảo trì"
                description="Cấu hình khung giờ mở cửa theo ngày trong tuần và các khoảng đóng sân bảo trì sẽ được triển khai ở giai đoạn tiếp theo."
              />
            }
          />
          <Route path="pricing" element={<OwnerPricingPage />} />
          <Route
            path="settings"
            element={
              <ComingSoonPage
                title="Cài đặt cụm sân"
                description="Trang quản lý thông tin cụm sân, chính sách đặt sân và mã QR sẽ được triển khai ở Giai đoạn 3 (T07 Frontend)."
              />
            }
          />
        </Route>
      </Route>

      <Route path="*" element={<Navigate to="/v/san-demo" replace />} />
    </Routes>
  );
}
