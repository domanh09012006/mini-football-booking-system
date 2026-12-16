import { Navigate, Route, Routes } from 'react-router-dom';
import { OwnerLayout } from './components/OwnerLayout';
import { ProtectedRoute } from './components/ProtectedRoute';
import { RequireVenue } from './components/RequireVenue';
import { ComingSoonPage } from './pages/ComingSoonPage';
import { LoginPage } from './pages/LoginPage';
import { OwnerPitchesPage } from './pages/OwnerPitchesPage';
import { OwnerPricingPage } from './pages/OwnerPricingPage';
import { OwnerSchedulePage } from './pages/OwnerSchedulePage';
import { OwnerSettingsPage } from './pages/OwnerSettingsPage';
import { OwnerVenueCreatePage } from './pages/OwnerVenueCreatePage';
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
          <Route path="venues/new" element={<OwnerVenueCreatePage />} />
          <Route element={<RequireVenue />}>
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
            <Route path="settings" element={<OwnerSettingsPage />} />
          </Route>
        </Route>
      </Route>

      <Route path="*" element={<Navigate to="/v/san-demo" replace />} />
    </Routes>
  );
}
