# HANDOFF.md: trạng thái dự án (cập nhật 21/12/2026)

Đọc AGENTS.md trước. File này ngắn gọn để agent tiếp theo đọc trong một lượt. Code là nguồn sự thật nếu có lệch.

## Đã xong và đã commit/push
- T01 đến T04: repo monorepo (backend/, frontend/, docs/), Docker Compose PostgreSQL, Flyway V1 (schema), V2 (seed demo), wireframe và Stitch.
- T05: API đăng ký/đăng nhập/me (JWT, BCrypt, role OWNER), kèm số điện thoại (migration V3, `PhoneNumbers`, `@ValidVietnamPhone`).
- T06: giao diện đăng ký/đăng nhập, AuthProvider, ProtectedRoute, khung điều hướng chủ sân.
- T07: CRUD cụm sân với `VenueAccessService` (kiểm tra quyền sở hữu), slug khóa sau khi tạo, 22 slug dành riêng, trang tạo cụm sân, trang Cài đặt có link và mã QR, trang công khai `/v/:slug` (giữ chỗ).

## T08 đến T10: đã commit (64f4f91, 1e8c17b, 7c0cf90), audit 21/12 xem docs/STATUS.md
- T08 sân (CRUD, không xóa, tối đa 30 sân/cụm), T09 giờ mở cửa (7 ngày, quy ước `24:00` qua `TimeOfDay`) và lịch bảo trì (closures), T10 bảng giá (price_rules chặn chồng nhau, coverage, price-quote) và `PriceCalculator` (hàm thuần, tiền số nguyên), giao diện B7, B8, B9 và thẻ hướng dẫn 3 bước.
- Audit: 0 lỗi CHẶN; 20/20 endpoint `/api/owner/**` kiểm tra quyền sở hữu đúng; `24:00` giữ nguyên; seed san-demo phủ giá kín (12/12 giá là bội số 1.000đ). Mật khẩu tài khoản demo đúng là `demo1234` (README, seed, test thống nhất).
- Còn treo: **Đã xử lý hết các mục treo sau audit T08–T10** (đang chờ commit):
  1. `.\gradlew.bat test --rerun-tasks` với Docker bật: **103/103 PASS** (43 unit + 60 integration); `bootRun` xác nhận Flyway validate `V1`–`V3` không lỗi checksum; live login `demo@sanbong.vn` / `demo1234` → 200.
  2. Đã sửa lỗi CAO: `PriceRuleService.getPriceQuote` validate `startTime` là bội số `slotStepMin` (trả 400 `errors.startTime`, giữ nguyên `IllegalArgumentException` trong `PriceCalculator`); live check `startTime=16:59` → 400.
  3. Giao diện: `OwnerLayout` chặn cả **Đăng xuất** và đổi cụm sân bằng `ConfirmModal` khi có thay đổi chưa lưu; `OwnerSchedulePage` chuyển sang `getVnTodayDateString(0)` (đã xóa `getLocalDateString`); `OwnerPricingPage` đồng bộ `quoteStartOptions`/`quoteStartTime` theo `slotStepMin`; đã xóa `ComingSoonPage.tsx`; `npm run build` PASS.
  4. Đã bổ sung test tích hợp: 401 cho POST/PUT/DELETE `/price-rules`, PUT chồng quy tắc khác → 409, `price-quote` (`startTime` lẻ/lệch bước, `durationMin=20, 0, 500` → 400).
  *(Còn lại các mục nhỏ mức THẤP và vài test biên phụ ngoài danh sách — xem `docs/STATUS.md`.)*

## Chưa làm (theo thứ tự)
1. T11 `SlotCalculator` (hàm thuần tính giờ trống) kèm unit test.
2. T12 API availability và tạo booking (bắt vi phạm constraint trả 409, dùng `PriceCalculator` để lưu giá).
3. T13 test đồng thời bằng Testcontainers (N request cùng sân và giờ, chỉ 1 thành công).
4. Tuần 3: trang đặt sân công khai, hủy bằng token, lưới lịch chủ sân, tạo lịch thủ công, backend AI. Tuần 4: deploy, lịch cố định hàng tuần, rate limit, giao diện AI, dùng thử, README và demo.

## Quyết định đã chốt
- Chỉ có tài khoản chủ sân; khách đặt sân không cần tài khoản.
- Slug cụm sân khóa sau khi tạo. Cụm sân của người khác trả 403 (đã ghi trong mục "Việc cần xem lại khi deploy").
- Không có DELETE cụm sân và sân; tắt sân thay cho xóa.
- Giá lưu theo từng lượt đặt; chưa hỗ trợ giá ngày lễ.
- JWT lưu localStorage (chấp nhận ở giai đoạn dev; ghi rủi ro XSS trong README).
- Seed demo (V2 và dòng cập nhật demo trong V3) PHẢI tách khỏi migration thường trước khi deploy.

## Việc phải làm trước khi deploy (T20)
- Tách seed demo, đặt `SPRING_PROFILES_ACTIVE=prod`, JWT_SECRET và DB_PASSWORD mạnh, rate limit đăng nhập (T21), kiểm tra header `Location` sau reverse proxy, tắt hoặc bảo vệ Swagger UI, đặt đúng CORS_ORIGIN.

## Cách cập nhật file này
Sau mỗi checkpoint: chuyển mục từ "Chưa làm" sang "Đã xong", ghi quyết định mới và điểm nghi ngờ, giữ ngắn gọn.
