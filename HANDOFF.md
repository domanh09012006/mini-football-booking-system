# HANDOFF.md: trạng thái dự án (cập nhật 31/12/2026)

Đọc AGENTS.md trước. File này ngắn gọn để agent tiếp theo đọc trong một lượt. Code là nguồn sự thật nếu có lệch.

## Đã xong và đã commit/push (commit mới nhất: `99d5c87`)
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
- T18 & T19 (commit `a7c6080`, `1150c3a`, `99d5c87`):
  - Backend: `GET /api/owner/venues/{id}/bookings?date=` (`findStartingInDay`, thêm `startTime`/`endTime` `"24:00"`/`seen`), `PATCH /api/owner/bookings/{id}/status`, `POST /api/owner/bookings/{id}/seen` (khóa hàng `findByIdForUpdate` chỉ trên `bookings`), `GET /api/owner/venues/{id}/bookings/unseen-count` (`EXPLAIN` dùng `idx_bookings_venue_start`, không thêm migration), `POST /api/owner/venues/{id}/bookings` (tạo lịch thủ công `PHONE`, `seen=true`, khóa sân `findByIdAndVenueIdForUpdate`, duration `[slotStepMin, 240]`, cho phép lượt đang diễn ra, không lộ `cancelToken` ở `Location`/log). Test: **154/154 PASS** (57 unit + 97 tích hợp); `*ConcurrencyIntegrationTest` chạy **2/2 lần liên tiếp PASS** (8/8 mỗi lượt, 0 deadlock).
  - Frontend: `OwnerSchedulePage` (màu `DESIGN.md`, chấm hổ phách chưa xem, ô trống bấm mở modal, cuộn ngang mobile cột giờ cố định, polling 30s + focus), `BookingDetailDrawer` (desktop drawer / mobile bottom sheet, tự gọi `seen`, `tel:`, ma trận nút trạng thái, xác nhận hủy), badge `unseen-count` ở `OwnerLayout` (sidebar + topbar), `ManualBookingModal` (`price-quote` trực tiếp, bỏ qua lặp tuần cho T21) + `ManualBookingLinkModal` sao chép `/bookings/<cancelToken>`. Build `npm run build` **PASS**.

## Đang dở (chưa commit)
- Đóng gói toàn bộ hệ thống bằng Docker (`docker compose up -d --build`, truy cập `http://localhost:3000`):
  - `backend/Dockerfile` (JDK 21 build + JRE 21 runtime non-root `app`, `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75`, `580MB`), `backend/.dockerignore`, `.gitattributes` thêm `gradlew text eol=lf`.
  - `frontend/Dockerfile` (Node 20 build + `nginx:1.27-alpine`, `74.6MB`), `frontend/.dockerignore`, `frontend/nginx.conf` (resolver `127.0.0.11`, gzip, cache immutable `/assets/*`, no-store `/index.html`, SPA fallback, `Referrer-Policy: no-referrer` + `X-Robots-Tag: noindex, nofollow` cho `/bookings/` và `/owner/`, `client_max_body_size 1m`). Không còn biến `VITE_*` trong code frontend.
  - `docker-compose.yml`: 3 service `db` (`127.0.0.1:5432`), `backend` (`127.0.0.1:8080`, bắt buộc `JWT_SECRET`, healthcheck `/dev/tcp`), `frontend` (`3000:80` mở LAN), tất cả `restart: unless-stopped`. Cập nhật `.env.example`, `README.md`, `AGENTS.md` mục 5, `docs/THIET_KE.md`.
  - Đã kiểm tra: build #1 `241.89s`, build #2 (cache) `5.12s`, `pgdata` giữ nguyên (`san-demo`), restart `backend` nginx tự phục hồi, `.\gradlew.bat test` PASS, `npm run build` PASS.
- T22 (chống lạm dụng, hạn chờ khóa, test quyền truy cập & bao phủ route):
  - Backend:
    - `RateLimiter` thuần Java (token bucket với `Clock`, `ConcurrentHashMap.compute`, dọn khóa hết hạn theo số lần gọi, trần khóa loại khóa sắp hết hạn trước) + `ClientIpResolver` (chỉ tin `X-Real-IP` từ `app.rate-limit.trusted-proxies`, bỏ qua `X-Forwarded-For`, không gọi DNS).
    - `@RateLimited` + `RateLimitInterceptor` + `app.rate-limit.*` (`application-dev.yml` nới `register-per-ip-per-hour: 30`; `application-test.yml` đặt `enabled: false`; `frontend/nginx.conf` ghi đè `X-Real-IP`/`X-Forwarded-For` trong `location ^~ /api/`). Giới hạn: đăng nhập (5 sai/15p theo `(IP, email)` + 20 sai/15p theo IP; kiểm tra trước mật khẩu; chỉ tính lần sai; xóa `(IP, email)` khi đúng), đăng ký (5/giờ/IP ở prod), tạo booking công khai (20/giờ/IP), availability (120/phút/IP), xem/hủy theo token (30/phút/IP dùng chung).
    - Hạn chờ khóa `app.booking.lock-timeout` (mặc định `3s`, `BookingProperties`) -> `SELECT set_config('lock_timeout', ..., true)` trong các transaction khóa sân/booking của `BookingService`; `SQLState 55P03` trả `503` *"Hệ thống đang bận, vui lòng thử lại"* kèm `Retry-After` qua `GlobalExceptionHandler` (giữ nguyên `409` cho deadlock/exclusion constraint).
    - Test quyền sở hữu & bao phủ route: `OwnerAccessControlIntegrationTest` (duyệt toàn bộ route `/api/owner/**` qua `RequestMappingHandlerMapping`, kiểm tra 401/403/404 và IDOR booking/cách ly `cancelToken`), `LockTimeoutIntegrationTest` (2 test `55P03` thật trên Testcontainers), `RateLimitIntegrationTest` (tự tạo cụm sân riêng và tính ngày từ `testClock + 10 ngày`, không đụng seed `san-demo`), `OwnerOpeningHoursAndClosuresIntegrationTest` (tính mọi mốc ngày closure và `Instant.now(clock)` từ bean `Clock`), `RateLimiterTest`, `ClientIpResolverTest`.
  - Frontend: `client.ts` đọc header `Retry-After`, trả `429` có đếm ngược cho rate limit (phân biệt với `429` vượt `maxPendingPerPhone`) và `503` khi hệ thống bận; `useRetryCooldown`, `ErrorBanner`, `AuthPage`, `BookingBottomSheet` (giữ form khi lỗi), `PublicVenuePage` (dừng retry/focus refetch khi đang cooldown `Retry-After`), `PublicBookingDetailPage`, `useOwnerData`.
  - Tài liệu & cấu hình: cập nhật `docker-compose.yml` (`RATE_LIMIT_ENABLED`, `BOOKING_LOCK_TIMEOUT`), `.env.example`, `AGENTS.md`, `README.md`, `docs/THIET_KE.md`.
  - Xác minh: backend `.\gradlew.bat test --rerun-tasks` **196/196 PASS** (22 suite, 0 lỗi, 0 bỏ qua); `*ConcurrencyIntegrationTest` + `LockTimeoutIntegrationTest` **3/3 lần liên tiếp PASS** (10/10 mỗi lượt); `npm run build` **PASS**; `docker compose up -d --build --wait` lên đủ 3 container (`db`, `backend`, `frontend`) khỏe mạnh; kiểm tra live `http://localhost:3000` (5 lần sai -> `401`, lần 6 -> `429`, `Retry-After: 180`).

## Chưa làm (theo thứ tự)
1. Tuần 3: backend AI (T17). Tuần 4: deploy (T20), lịch cố định hàng tuần (T21), giao diện AI (T23), dùng thử (T24), polish mobile/lỗi (T25), README + demo (T26).

## Quyết định đã chốt
- Chỉ có tài khoản chủ sân; khách đặt sân không cần tài khoản.
- Slug cụm sân khóa sau khi tạo. Cụm sân của người khác trả 403 (đã ghi trong mục "Việc cần xem lại khi deploy").
- Không có DELETE cụm sân và sân; tắt sân thay cho xóa.
- Giá lưu theo từng lượt đặt; chưa hỗ trợ giá ngày lễ.
- JWT lưu localStorage (chấp nhận ở giai đoạn dev; ghi rủi ro XSS trong README).
- Seed demo (V2 và dòng cập nhật demo trong V3) PHẢI tách khỏi migration thường trước khi deploy.

- T22: `RateLimiter` dùng token bucket thuần Java (dễ dùng `Retry-After` chính xác); chỉ tin `X-Real-IP` khi remote address thuộc `app.rate-limit.trusted-proxies` (bỏ qua `X-Forwarded-For`); `lock_timeout` đặt cục bộ theo transaction qua `set_config(..., true)` để tránh rò rỉ trên Hikari pool, `55P03` trả `503`.

## Việc phải làm trước khi deploy (T20)
- Tách seed demo, đặt `SPRING_PROFILES_ACTIVE=prod`, JWT_SECRET và DB_PASSWORD mạnh, kiểm tra `frontend/nginx.conf` (`X-Real-IP`/`X-Forwarded-For`) và `app.rate-limit.trusted-proxies` nếu đứng sau reverse proxy/CDN ngoài, kiểm tra header `Location` sau reverse proxy, tắt hoặc bảo vệ Swagger UI, đặt đúng CORS_ORIGIN.

## Cách cập nhật file này
Sau mỗi checkpoint: chuyển mục từ "Chưa làm" sang "Đã xong", ghi quyết định mới và điểm nghi ngờ, giữ ngắn gọn.
