# HANDOFF.md: trạng thái dự án (cập nhật 29/12/2026)

Đọc AGENTS.md trước. File này ngắn gọn để agent tiếp theo đọc trong một lượt. Code là nguồn sự thật nếu có lệch.

## Đã xong và đã commit/push (commit mới nhất: `ca35dcc`)
- T01 đến T03: repo monorepo (backend/, frontend/, docs/), Docker Compose PostgreSQL, Flyway V1 (schema), V2 (seed demo), wireframe và Stitch. *(Ghi chú: T04 phỏng vấn 3–5 chủ sân — chưa xác minh được từ code.)*
- T05: API đăng ký/đăng nhập/me (JWT, BCrypt, role OWNER), kèm số điện thoại (migration V3, `PhoneNumbers`, `@ValidVietnamPhone`).
- T06: giao diện đăng ký/đăng nhập, AuthProvider, ProtectedRoute, khung điều hướng chủ sân.
- T07: CRUD cụm sân với `VenueAccessService` (kiểm tra quyền sở hữu), slug khóa sau khi tạo, 22 slug dành riêng, trang tạo cụm sân, trang Cài đặt có link và mã QR, trang công khai `/v/:slug` (giữ chỗ).
- T08 đến T10 + xử lý các mục treo sau audit (commit `64f4f91`–`111e67f`, xem `docs/STATUS.md` và `docs/PROGRESS.md`):
  - T08 sân (CRUD, không xóa, tối đa 30 sân/cụm), T09 giờ mở cửa (7 ngày, quy ước `24:00` qua `TimeOfDay`) và lịch bảo trì (closures), T10 bảng giá (chặn chồng nhau, coverage, price-quote đã validate `startTime` theo `slotStepMin`) và `PriceCalculator` (hàm thuần, tiền số nguyên), giao diện B7, B8, B9 và thẻ hướng dẫn 3 bước.
  - Guard `UnsavedChanges` chặn cả Đăng xuất và đổi cụm sân; `OwnerSchedulePage` dùng `getVnTodayDateString(0)`; đã xóa `ComingSoonPage.tsx`; bổ sung test 401 POST/PUT/DELETE `/price-rules`, PUT overlap 409, `price-quote` bounds.
- T11 (commit `609b7b4`, `5f353fb`): `SlotCalculator` thuần (14 unit test) + endpoint công khai `GET /api/public/venues/{slug}/availability` (8 test tích hợp, 125/125 test PASS).
- T12 & T13 (commit `0383876`, `ca35dcc`): API đặt sân công khai `POST /api/public/venues/{slug}/bookings` + khóa bi quan theo từng sân (sửa lỗi deadlock GiST `40P01`) + `BookingConcurrencyIntegrationTest` (3/3 lần chạy liên tiếp PASS, 138/138).
- T14: endpoint công khai `GET /api/public/venues/{slug}` (không lộ `ownerId`, lọc sân `active = true`, giờ `"HH:mm"` gồm `"24:00"`) đã xong và có test.
- T18 (một phần): đã có `GET /api/owner/venues/{id}/bookings?date=` và lưới lịch cơ bản (`OwnerSchedulePage.tsx`).

## Đang dở (chưa commit)
- T15 & T16 (backend + frontend) đã hoàn tất:
  - Backend T16: `GET /api/public/bookings/{cancelToken}`, `POST /api/public/bookings/{cancelToken}/cancel` (`PublicBookingTokenController`, `PublicBookingDetailResponse`, `CancelBlockedReason`, `CancelDeadlinePassedException`, khóa hàng bi quan `SELECT ... FOR UPDATE` chỉ trên `bookings`, `PublicBookingTokenIntegrationTest` 7/7 PASS). Full backend test: **145/145 PASS** (57 unit + 88 tích hợp).
  - Frontend T15: trang đặt sân công khai `/v/:slug` (`PublicVenuePage`, `BookingBottomSheet` A3, `BookingConflictModal` A6, `schemas/publicBooking.ts`); đã xóa sạch code mock cũ (`useMockAvailability`, `estimateMockPrice`, `*Mock`, `SimulatedBookingConfirmation`). Chưa hiện ô AI (dành cho T23).
  - Frontend T16: trang xem & hủy `/bookings/:cancelToken` (`PublicBookingDetailPage`, Stitch A4/A5/A5 hết hạn, đồng bộ `StatusBadge` theo `docs/DESIGN.md`, không hiển thị/lưu SĐT khách). `npm run build` xanh.

## Chưa làm (theo thứ tự)
1. Tuần 3: backend AI (T17), phần còn lại lưới lịch chủ sân B3/status/seen (T18), tạo lịch thủ công B4 (T19). Tuần 4: deploy (T20), lịch cố định hàng tuần (T21), rate limit đăng nhập/AI/booking + test IDOR booking (T22), giao diện AI (T23), dùng thử (T24), polish mobile/lỗi (T25), README + demo (T26).

## Quyết định đã chốt
- Chỉ có tài khoản chủ sân; khách đặt sân không cần tài khoản.
- Slug cụm sân khóa sau khi tạo. Cụm sân của người khác trả 403 (đã ghi trong mục "Việc cần xem lại khi deploy").
- Không có DELETE cụm sân và sân; tắt sân thay cho xóa.
- Giá lưu theo từng lượt đặt; chưa hỗ trợ giá ngày lễ.
- JWT lưu localStorage (chấp nhận ở giai đoạn dev; ghi rủi ro XSS trong README).
- Seed demo (V2 và dòng cập nhật demo trong V3) PHẢI tách khỏi migration thường trước khi deploy.

## Việc phải làm trước khi deploy (T20)
- Tách seed demo, đặt `SPRING_PROFILES_ACTIVE=prod`, JWT_SECRET và DB_PASSWORD mạnh, rate limit đăng nhập (T22; T21 là lịch cố định hàng tuần), kiểm tra header `Location` sau reverse proxy, tắt hoặc bảo vệ Swagger UI, đặt đúng CORS_ORIGIN.

## Cách cập nhật file này
Sau mỗi checkpoint: chuyển mục từ "Chưa làm" sang "Đã xong", ghi quyết định mới và điểm nghi ngờ, giữ ngắn gọn.
