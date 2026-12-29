# HANDOFF.md: trạng thái dự án (cập nhật 29/12/2026)

Đọc AGENTS.md trước. File này ngắn gọn để agent tiếp theo đọc trong một lượt. Code là nguồn sự thật nếu có lệch.

## Đã xong và đã commit/push (commit mới nhất: `48a06f1`)
- T01 đến T03: repo monorepo (backend/, frontend/, docs/), Docker Compose PostgreSQL, Flyway V1 (schema), V2 (seed demo), wireframe và Stitch. *(Ghi chú: T04 phỏng vấn 3–5 chủ sân — chưa xác minh được từ code.)*
- T05: API đăng ký/đăng nhập/me (JWT, BCrypt, role OWNER), kèm số điện thoại (migration V3, `PhoneNumbers`, `@ValidVietnamPhone`).
- T06: giao diện đăng ký/đăng nhập, AuthProvider, ProtectedRoute, khung điều hướng chủ sân.
- T07: CRUD cụm sân với `VenueAccessService` (kiểm tra quyền sở hữu), slug khóa sau khi tạo, 22 slug dành riêng, trang tạo cụm sân, trang Cài đặt có link và mã QR, trang công khai `/v/:slug`.
- T08 đến T10 + xử lý các mục treo sau audit (commit `64f4f91`–`111e67f`, xem `docs/STATUS.md` và `docs/PROGRESS.md`):
  - T08 sân (CRUD, không xóa, tối đa 30 sân/cụm), T09 giờ mở cửa (7 ngày, quy ước `24:00` qua `TimeOfDay`) và lịch bảo trì (closures), T10 bảng giá (chặn chồng nhau, coverage, price-quote đã validate `startTime` theo `slotStepMin`) và `PriceCalculator` (hàm thuần, tiền số nguyên), giao diện B7, B8, B9 và thẻ hướng dẫn 3 bước.
  - Guard `UnsavedChanges` chặn cả Đăng xuất và đổi cụm sân; `OwnerSchedulePage` dùng `getVnTodayDateString(0)`; đã xóa `ComingSoonPage.tsx`; bổ sung test 401 POST/PUT/DELETE `/price-rules`, PUT overlap 409, `price-quote` bounds.
- T11 (commit `609b7b4`, `5f353fb`): `SlotCalculator` thuần (14 unit test) + endpoint công khai `GET /api/public/venues/{slug}/availability` (8 test tích hợp, 125/125 test PASS).
- T12 & T13 (commit `0383876`, `ca35dcc`): API đặt sân công khai `POST /api/public/venues/{slug}/bookings` + khóa bi quan theo từng sân (sửa lỗi deadlock GiST `40P01`) + `BookingConcurrencyIntegrationTest`.
- T14: endpoint công khai `GET /api/public/venues/{slug}` (không lộ `ownerId`, lọc sân `active = true`, giờ `"HH:mm"` gồm `"24:00"`).
- T15 & T16 (commit `2663487`, `23ca4b5`, `48a06f1`): backend xem/hủy bằng `cancelToken` (`PublicBookingTokenController`, khóa hàng `FOR UPDATE`), frontend trang đặt sân `/v/:slug` (`PublicVenuePage`, A1/A3/A6) và trang xem/hủy `/bookings/:cancelToken` (`PublicBookingDetailPage`, A4/A5). Đã xóa toàn bộ code mock cũ.
- T18 & T19 (backend + frontend Stitch B2, B2-Mobile, B3, B4, B5):
  - Backend: `GET /api/owner/venues/{id}/bookings?date=` (`findStartingInDay`, thêm `startTime`/`endTime` `"24:00"`/`seen`), `PATCH /api/owner/bookings/{id}/status`, `POST /api/owner/bookings/{id}/seen` (khóa hàng `findByIdForUpdate` chỉ trên `bookings`), `GET /api/owner/venues/{id}/bookings/unseen-count` (`EXPLAIN` dùng `idx_bookings_venue_start`, không thêm migration), `POST /api/owner/venues/{id}/bookings` (tạo lịch thủ công `PHONE`, `seen=true`, khóa sân `findByIdAndVenueIdForUpdate`, duration `[slotStepMin, 240]`, cho phép lượt đang diễn ra, không lộ `cancelToken` ở `Location`/log). Test: **154/154 PASS** (57 unit + 97 tích hợp); `*ConcurrencyIntegrationTest` chạy **2/2 lần liên tiếp PASS** (8/8 mỗi lượt, 0 deadlock).
  - Frontend: `OwnerSchedulePage` (màu `DESIGN.md`, chấm hổ phách chưa xem, ô trống bấm mở modal, cuộn ngang mobile cột giờ cố định, polling 30s + focus), `BookingDetailDrawer` (desktop drawer / mobile bottom sheet, tự gọi `seen`, `tel:`, ma trận nút trạng thái, xác nhận hủy), badge `unseen-count` ở `OwnerLayout` (sidebar + topbar), `ManualBookingModal` (`price-quote` trực tiếp, bỏ qua lặp tuần cho T21) + `ManualBookingLinkModal` sao chép `/bookings/<cancelToken>`. Build `npm run build` **PASS**.

## Đang dở (chưa commit)
- Không có.

## Chưa làm (theo thứ tự)
1. Tuần 3: backend AI (T17). Tuần 4: deploy (T20), lịch cố định hàng tuần (T21), rate limit đăng nhập/AI/booking + test IDOR booking (T22), giao diện AI (T23), dùng thử (T24), polish mobile/lỗi (T25), README + demo (T26).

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
