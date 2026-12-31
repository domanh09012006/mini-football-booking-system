# Thiết kế nền tảng: Hệ thống đặt sân bóng mini

## 1. Kiến trúc tổng thể

```mermaid
flowchart LR
  K[Khách\ntrình duyệt điện thoại] -->|HTTPS| FE
  C[Chủ sân\ntrình duyệt] -->|HTTPS| FE
  FE[React SPA\nnginx] -->|REST JSON| BE[Spring Boot\nmodular monolith]
  BE -->|JDBC| DB[(PostgreSQL 16)]
  BE -->|HTTPS, chỉ khi bật AI| AI[Claude API]
```

- **Modular monolith**: một backend, chia package theo nghiệp vụ. Không dùng microservice (quá nặng cho 80 giờ).
- **Stateless**: xác thực bằng JWT, không giữ session; dễ chạy bằng Docker.
- **Database là nơi chặn trùng sân cuối cùng** (exclusion constraint), code chỉ kiểm tra sớm để báo lỗi thân thiện.
- **AI chỉ trích xuất ý định**; khung giờ trống và giá luôn do code và database tính.

## 2. Cấu trúc repo

```
mini-football-booking-system/
├── backend/
│   ├── src/main/java/com/example/minifootballbookingsystem/
│   │   ├── auth/        # đăng ký, đăng nhập, JWT, SecurityConfig
│   │   ├── venue/       # cụm sân, slug, chính sách (hủy, đặt trước)
│   │   ├── pitch/       # sân, giờ mở cửa, closures
│   │   ├── pricing/     # price_rules, PriceCalculator (hàm thuần)
│   │   ├── booking/     # SlotCalculator (hàm thuần), BookingService, series
│   │   ├── ai/          # IntentParser (interface), ClaudeIntentParser, validate
│   │   └── common/      # ProblemDetail handler, rate limit, Clock, utils
│   ├── src/main/resources/{application.yml, db/migration/}
│   └── src/test/java/com/example/minifootballbookingsystem/  # unit + Testcontainers
├── frontend/            # React + Vite + TS (src/{pages/, components/, api/, hooks/, types/, utils/})
├── docs/                # THIET_KE.md, DESIGN.md, screens.md
├── docker-compose.yml
├── .env.example
├── .gitignore
├── .gitattributes
└── README.md
```

Mỗi package gồm: `Controller` → `Service` → `Repository` + `dto/` + `entity/`. Controller không chứa nghiệp vụ.

## 3. Mô hình dữ liệu

```mermaid
erDiagram
  users ||--o{ venues : owns
  venues ||--o{ pitches : has
  venues ||--o{ opening_hours : has
  venues ||--o{ price_rules : has
  pitches ||--o{ closures : has
  venues ||--o{ bookings : has
  pitches ||--o{ bookings : booked
  booking_series ||--o{ bookings : groups
```

Chi tiết trong `V1__init.sql` (đã chạy thử trên PostgreSQL 16). Các quyết định chính:

| Quyết định | Lý do |
|---|---|
| Lưu `start_at`, `end_at` kiểu `TIMESTAMPTZ` (UTC) | Tránh lỗi múi giờ; hiển thị theo `venues.timezone` |
| `opening_hours`, `price_rules` lưu `TIME` theo giờ địa phương của cụm sân | "Mở cửa 6:00" luôn là 6:00 giờ Việt Nam |
| `close_time` / `end_time` cho phép `24:00` (quy ước `TimeOfDay`) | Sân đá đến nửa đêm. Vì `java.time.LocalTime` không biểu diễn được `24:00`, backend dùng value object dùng chung `common.time.TimeOfDay` (lưu số phút `0..1440`) kết hợp Hibernate `TimeOfDayUserType` (đọc chuỗi `TIME` gốc từ PostgreSQL và ghi bằng `Types.OTHER` để lưu đúng `TIME '24:00:00'`, không biến thành `23:59` hay `00:00`). API nhận/trả `"HH:mm"`; `"24:00"` chỉ hợp lệ cho giờ kết thúc (`closeTime`/`endTime`) |
| Exclusion constraint theo `pitch_id` + `tstzrange`, bỏ qua booking `CANCELLED` | Chặn trùng giờ kể cả khi 2 request song song; hủy xong đặt lại được |
| Đặt sát nhau (19:30 kết thúc, 19:30 bắt đầu) hợp lệ | `tstzrange` mặc định nửa mở `[start, end)` |
| Tiền lưu `INT` đồng & công thức tính giá (`PriceCalculator`) | Không dùng số thực cho tiền. `price_per_hour` là số nguyên `0..10.000.000` và **bắt buộc là bội số của 1.000đ** (cho phép `0` miễn phí). Thời lượng đặt/báo giá là bội số của 15 phút → mỗi đoạn tính `amount = price_per_hour * minutes / 60` bằng **số học số nguyên luôn chia hết** (không cần làm tròn, không sai số dấu phẩy động). Khung giờ nửa mở `[startTime, endTime)`, nối liền `17:00`/`17:00` hợp lệ, cấm chồng chéo cùng `venue` + `pitchType` + thứ (khóa pessimistic dòng `venues` khi tạo/sửa/xóa, tối đa 100 quy tắc/cụm) |
| `cancel_token` ngẫu nhiên, `UNIQUE` | Khách hủy không cần tài khoản |
| `seen_by_owner` | Chủ sân thấy lượt đặt mới (thay cho thông báo ngoài) |
| `source`: ONLINE / PHONE / AI | Thống kê nguồn đặt |
| `users.phone` (`VARCHAR(20)`, nullable, **không đặt `UNIQUE`**) | Lưu dạng chuẩn hóa `^0[0-9]{9}$` (`V3__add_user_phone.sql`). Cho phép `NULL` để tương thích tài khoản cũ; bắt buộc ở API đăng ký mới. Không đặt `UNIQUE` để không chặn trường hợp dùng chung số hotline hoặc chủ sân tạo nhiều tài khoản |
| `venues.slug` **khóa bất biến sau khi tạo** + danh sách dành riêng | Chuẩn hóa trim + chữ thường, khớp `^[a-z0-9]+(-[a-z0-9]+)*$` (3–60 ký tự), không đổi qua `PUT` để tránh gãy link `/v/{slug}` và mã QR đã in. Chặn trùng bằng `UNIQUE` DB (`venues_slug_key` → 409). Danh sách slug dành riêng (`VenueSlugs.RESERVED_SLUGS`): `admin`, `api`, `login`, `register`, `logout`, `owner`, `v`, `app`, `www`, `static`, `assets`, `docs`, `swagger-ui`, `v3`, `health`, `actuator`, `public`, `auth`, `dashboard`, `settings`, `help`, `support` |
| Lịch cố định = nhiều booking cùng `series_id` | Mỗi buổi vẫn chịu constraint |

Chưa làm ở V1 (có chủ đích): sân ghép cha-con, đặt cọc, tài khoản khách, **giá riêng cho ngày lễ/Tết** (bảng giá chỉ áp dụng theo thứ trong tuần 1..7 và khung giờ).

## 4. Thiết kế API

Quy ước: JSON, thời gian ISO-8601 có offset, tiền là số nguyên VND, lỗi theo chuẩn RFC 7807 (`ProblemDetail`).

**Công khai (không cần đăng nhập)**

| Method | Đường dẫn | Mục đích |
|---|---|---|
| GET | `/api/public/venues/{slug}` | Thông tin cụm sân, các sân, chính sách, bảng giá |
| GET | `/api/public/venues/{slug}/availability?date=&durationMin=&pitchType=` | Giờ trống kèm giá theo từng sân `active` (`date` định dạng `YYYY-MM-DD`, từ hôm nay theo múi giờ cụm đến `today + maxAdvanceDays`; `durationMin` chỉ `60`/`90`/`120` và chia hết cho `slotStepMin`; `pitchType` tùy chọn). Trả `{ venue: { name, slug, timezone, slotStepMin }, date, durationMin, pitches: [{ pitchId, name, type, slots: [{ startTime, endTime, startAt, endAt, price }] }] }` (`startTime`/`endTime` là `"HH:mm"`, có `"24:00"`, `startAt`/`endAt` ISO-8601 UTC; không lộ thông tin khách, `ownerId`, id booking hay lý do closure) |
| POST | `/api/public/venues/{slug}/bookings` | Đặt sân công khai: `{ pitchId, startAt, durationMin, customerName, phone, teamName? }` (bỏ qua mọi trường giá/trạng thái/nguồn/owner/venue client gửi). Trả `201 Created` + header `Location: /api/public/bookings/{cancelToken}` + `{ cancelToken, status, venue: { name, slug }, pitch: { name, type }, startTime, endTime, startAt, endAt, durationMin, price, customerName, teamName, cancelDeadline }` (không trả id booking, SĐT hay `ownerId`) |
| GET | `/api/public/bookings/{cancelToken}` | Xem chi tiết lượt đặt qua mã hủy: `{ status, venue: { name, address, phone, slug }, pitch: { name, type }, startTime, endTime, startAt, endAt, durationMin, price, customerName, teamName, cancelDeadline, canCancel, cancelBlockedReason }`. `canCancel = status == CONFIRMED && now <= cancelDeadline` (theo `Clock`); `cancelBlockedReason` là `null` hoặc `ALREADY_CANCELLED` / `DEADLINE_PASSED` / `NOT_CANCELLABLE`. Không trả id booking, SĐT khách, `ownerId`, `cancelToken`. Token lạ hoặc sai định dạng đều trả `404` cùng một thông báo |
| POST | `/api/public/bookings/{cancelToken}/cancel` | Hủy lượt đặt bằng mã hủy (khóa hàng bi quan `SELECT ... FOR UPDATE` trên riêng bảng `bookings` để tránh đua với chủ sân đổi trạng thái). Đã `CANCELLED` → `200` idempotent (không ghi DB lại); `COMPLETED`/`NO_SHOW` → `409` *"Lượt đặt này không thể hủy"*; quá `cancelDeadline` → `409` *"Đã quá hạn hủy. Vui lòng liên hệ sân"* kèm `venuePhone`. Hợp lệ: đặt `CANCELLED` và `seen_by_owner = false`, không thêm cột `cancelled_at`. Không log `cancelToken`, tên khách hay SĐT |
| POST | `/api/public/venues/{slug}/ai/suggest` | Câu tự nhiên → gợi ý giờ |

*(Route frontend công khai tương ứng: `/v/:slug` cho trang đặt sân A1/A3/A6 — đã gỡ mock, chưa bật ô AI; `/bookings/:cancelToken` cho trang xem/hủy A4/A5 — không hiển thị hay lưu SĐT khách.)*

**Chủ sân (JWT, role OWNER)**

| Method | Đường dẫn | Mục đích |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login` | Đăng ký (`{ email, password, phone }` → 201, role `OWNER`), đăng nhập (`{ email, password }` → 200), trả JWT và `user: { id, email, role, phone }` (`phone` không đưa vào JWT claims) |
| GET | `/api/auth/me` | Lấy thông tin tài khoản hiện tại (`id`, `email`, `role`, `phone`) từ JWT |
| GET | `/api/owner/venues` | Danh sách cụm sân của chủ sân hiện tại (sắp xếp theo `created_at`), không trả `ownerId` |
| POST | `/api/owner/venues` | Tạo cụm sân mới (`201 Created` + header `Location` + `VenueResponse`), lấy chủ sân từ JWT, `timezone = Asia/Ho_Chi_Minh`, SĐT chuẩn hóa qua `PhoneNumbers` |
| GET | `/api/owner/venues/slug-available?slug=` | Kiểm tra slug khả dụng (`{ available, reason?: "TAKEN" \| "RESERVED" \| "INVALID" }`) |
| GET | `/api/owner/venues/{id}` | Xem chi tiết cụm sân thuộc sở hữu của tôi (`404` nếu không tồn tại, `403` nếu không phải chủ) |
| PUT | `/api/owner/venues/{id}` | Cập nhật thông tin và chính sách cụm sân (bỏ qua `slug` nếu gửi lên; slug không đổi sau khi tạo) |
| GET | `/api/owner/venues/{venueId}/pitches` | Danh sách sân của cụm (sắp theo tên), kèm `upcomingBookings` (booking `CONFIRMED` có `start_at > now`) |
| POST | `/api/owner/venues/{venueId}/pitches` | Tạo sân mới (`201` + `Location`, mặc định `active = true`, tối đa 30 sân/cụm, tên không trùng không phân biệt hoa thường → `409`) |
| PUT | `/api/owner/venues/{venueId}/pitches/{pitchId}` | Cập nhật tên, loại sân, trạng thái bật/tắt (đổi `type` khi còn booking tương lai → `409`; tắt sân vẫn cho phép, không tự hủy booking; không có `DELETE`) |
| GET | `/api/owner/venues/{venueId}/opening-hours` | Luôn trả đủ 7 ngày (`weekday` 1..7, 1 = Thứ Hai); ngày không có bản ghi trả `closed = true`, giờ `null` |
| PUT | `/api/owner/venues/{venueId}/opening-hours` | Thay thế toàn bộ 7 ngày trong 1 transaction; giờ theo bội số `slotStepMin`, `openTime < closeTime`, tối đa `24:00` |
| GET | `/api/owner/venues/{venueId}/price-rules` | Danh sách quy tắc giá (sắp theo `pitchType`, thứ nhỏ nhất, `startTime`; `weekdays` đã sắp tăng dần) |
| POST | `/api/owner/venues/{venueId}/price-rules` | Tạo quy tắc giá (`201` + `Location`, tối đa 100 quy tắc/cụm; chồng khung giờ → `409` kèm thông tin `conflict`) |
| PUT | `/api/owner/venues/{venueId}/price-rules/{ruleId}` | Cập nhật quy tắc giá (không tính xung đột với chính nó; quy tắc cụm khác → `404`) |
| DELETE | `/api/owner/venues/{venueId}/price-rules/{ruleId}` | Xóa quy tắc giá (`204`; không ảnh hưởng giá đã lưu ở `bookings.price`) |
| GET | `/api/owner/venues/{venueId}/price-rules/coverage` | Kiểm tra khoảng giờ mở cửa chưa phủ giá theo loại sân đang `active` (`{ complete, gaps, notes }`; chưa cấu hình giờ mở cửa → `complete = true` kèm `notes`) |
| GET | `/api/owner/venues/{venueId}/price-quote?pitchType=&date=&startTime=&durationMin=` | Xem trước giá theo múi giờ cụm (`durationMin` 15..480, bội số 15); thiếu giá vẫn trả `200` với `priceAvailable = false` và `missing` |
| GET | `/api/owner/venues/{venueId}/closures?includePast=false` | Danh sách khoảng đóng sân/bảo trì (mặc định `end_at >= now`), sắp theo `startAt` |
| POST | `/api/owner/venues/{venueId}/closures` | Tạo lịch đóng sân cho 1–30 sân thuộc cụm trong 1 transaction (`201`), trả thêm `conflictingBookings` theo từng sân, không tự hủy booking |
| DELETE | `/api/owner/venues/{venueId}/closures/{closureId}` | Xóa khoảng đóng sân thuộc cụm (`204`; closure của cụm khác → `404`) |
| GET | `/api/owner/venues/{id}/bookings?date=` | Dữ liệu lượt đặt **bắt đầu** trong ngày (theo múi giờ cụm; booking vắt qua nửa đêm hiển thị ở ngày bắt đầu). Bổ sung `startTime`, `endTime` (hỗ trợ `"24:00"`), `seen` bên cạnh các trường hiện có (`id`, `venueId`, `pitchId`, `pitchName`, `pitchType`, `customerName`, `phone`, `teamName`, `startAt`, `endAt`, `price`, `status`, `source`, `seenByOwner`, `createdAt`) |
| GET | `/api/owner/venues/{id}/bookings/unseen-count` | Đếm lượt đặt chưa xem còn hiệu lực (`seen_by_owner = false AND end_at > now`), trả `{ count, since }` (`since` là `created_at` sớm nhất hoặc `null`). Kết quả `EXPLAIN` trên PostgreSQL 16 đã dùng `Index Scan using idx_bookings_venue_start` nên chưa cần thêm migration; khi dữ liệu rất lớn có thể cân nhắc partial index `WHERE seen_by_owner = false` |
| POST | `/api/owner/venues/{id}/bookings` | Tạo lịch thủ công (source = `PHONE`, `seen_by_owner = true`, khóa bi quan `PitchRepository.findByIdAndVenueIdForUpdate` để tránh deadlock GiST). Không áp dụng `minNoticeMin`, `maxAdvanceDays`, `maxPendingPerPhone`; `durationMin` là bội số `slotStepMin` trong `[slotStepMin, 240]`; cho phép lượt đang diễn ra (`endAt > now`). Trả `201` kèm `{ id, cancelToken, pitchId, pitchName, startAt, endAt, startTime, endTime, price, status, source }` (không đưa `cancelToken` vào header `Location`, không log PII/token) |
| POST | `/api/owner/venues/{id}/booking-series` | Lịch cố định N tuần |
| PATCH | `/api/owner/bookings/{id}/status` | Đổi trạng thái (khóa hàng bi quan `BookingRepository.findByIdForUpdate` chỉ trên `bookings` để không đua với khách tự hủy T16). Ma trận: `CONFIRMED → COMPLETED/NO_SHOW` chỉ khi `now >= startAt` (ngược lại `409` *"Chưa đến giờ đá"*); `CONFIRMED → CANCELLED` mọi lúc (giữ nguyên `seen_by_owner`); `COMPLETED/NO_SHOW → CONFIRMED` hoặc chuyển qua lại giữa hai trạng thái (không sang `CANCELLED` → `409`); từ `CANCELLED` sang trạng thái khác → `409` *"Lượt đặt đã hủy, hãy tạo lịch mới"*; giữ nguyên trạng thái hiện tại → `200` idempotent |
| POST | `/api/owner/bookings/{id}/seen` | Đánh dấu `seen_by_owner = true` (khóa hàng `bookings`, idempotent), trả `204 No Content` |

Mã lỗi: `400` dữ liệu sai, `401` chưa đăng nhập, `403` không phải chủ cụm sân, `404` không tìm thấy, `409` trùng giờ, `429` vượt rate limit.

## 5. Luồng chính: tạo booking

`POST /api/public/venues/{slug}/bookings` (không cần đăng nhập) thực thi trong **một transaction** theo đúng thứ tự:
1. Tìm `venue` theo `slug` (thiếu → `404`). Tìm sân thuộc `venue` và `active = true` bằng **khóa bi quan theo từng sân** (`PitchRepository.findByIdAndVenueIdForUpdate`, `SELECT ... FOR UPDATE`; thiếu, thuộc cụm khác, hoặc đã tắt đều → `404` cùng thông báo để không lộ sự tồn tại). Khóa chỉ ở phạm vi từng `pitch_id` nên các sân khác nhau vẫn chạy song song hoàn toàn, đồng thời loại bỏ deadlock GiST (`40P01`) trên PostgreSQL 16 khi nhiều giao dịch cùng chèn khung giờ chồng nhau trên một sân.
2. Validate cấu trúc (`400` `ProblemDetail` gắn lỗi theo từng trường): `durationMin` ∈ `{60, 90, 120}` và chia hết cho `slotStepMin`; `startAt` không ở quá khứ, `>= now + minNoticeMin`, không vượt `maxAdvanceDays` theo múi giờ cụm (dùng bean `Clock`), không rơi vào ngày nghỉ (thông báo riêng), nằm gọn trong `[openTime, closeTime]` (hỗ trợ `24:00`), chẵn giây/nano giây và cách `openTime` một bội số `slotStepMin`.
3. Kiểm tra chồng lấn nửa mở `[startAt, endAt)` (chạm sát hợp lệ): đè `closures` → `409` *"Sân đang đóng hoặc bảo trì vào khung giờ này"*; đè booking khác `CANCELLED` → `409` *"Khung giờ vừa có người đặt, vui lòng chọn giờ khác"*.
4. Gọi `PriceCalculator` với `price_rules` của cụm và loại sân (không nhận giá từ client); nếu `PriceNotAvailableException` → `409` *"Khung giờ này chưa có giá, vui lòng liên hệ sân"*. Giá lưu cố định vào `bookings.price`.
5. Giới hạn lượt chờ theo SĐT đã chuẩn hóa (`PhoneNumbers.normalize`): đếm booking cùng `venue`, `phone`, `status = CONFIRMED`, `start_at > now`. Nếu `>= maxPendingPerPhone` → `429` thông báo tiếng Việt nêu giới hạn. *(Ghi chú: ở V1, kiểm tra này không khóa dòng theo SĐT nên không tuyệt đối chính xác khi nhiều request song song cùng một SĐT — chấp nhận.)*
6. Sinh `cancel_token` từ 32 byte `SecureRandom` mã hóa Base64 URL-safe không padding (43 ký tự, cột `VARCHAR(64)`). `INSERT` với `status = CONFIRMED`, `source = ONLINE`, `seen_by_owner = false` rồi `flush()`. Nếu vi phạm `no_overlapping_bookings` khi đua nhau cùng lúc → `GlobalExceptionHandler` trả `409` *"Khung giờ vừa có người đặt, vui lòng chọn giờ khác"*. Không log `cancelToken`, tên khách hay SĐT.

Mã lỗi tóm tắt: `400` dữ liệu/khung giờ sai cấu trúc · `404` cụm sân/sân không tồn tại hoặc đã tắt · `409` trùng booking, chồng closure hoặc chưa có giá · `429` vượt `maxPendingPerPhone`.

Tính giờ trống (`SlotCalculator`, package `booking.calculator`) là **hàm thuần** (không phụ thuộc Spring/JPA/DB, dùng 3 record riêng `DailyOpening`, `BusyInterval`, `TimeSlot` và `TimeOfDay`):
- **Đầu vào:** `date` (`LocalDate`), `zone` (`ZoneId`), `opening` (`DailyOpening` hoặc `null` nếu nghỉ cả ngày), `busy` (danh sách khoảng bận `[start, end)` gồm booking khác `CANCELLED` và closure — hàm không sửa danh sách đầu vào), `durationMin`, `stepMin` (`15`, `30` hoặc `60`), `earliestStart` (`>=`), `latestStartExclusive` (tùy chọn, `<`).
- **Xử lý ngày giờ địa phương & `24:00`:** tính mốc mở/đóng theo `ZoneId` bằng `java.time`; riêng `closeTime = 24:00` ánh xạ sang `00:00` của **ngày kế tiếp** (`date.plusDays(1).atStartOfDay(zone)`), không dùng `23:59` và không cộng cứng offset.
- **Lưới ứng viên & quy ước chạm sát:** ứng viên bắt đầu từ `openTime`, bước `stepMin`; `openTime` phải nằm trên lưới `stepMin` (sai ném `IllegalArgumentException`, API validate trước). Ứng viên hợp lệ khi `(start + duration) <= close`, `start >= earliestStart`, `start < latestStartExclusive` (nếu có) và không chồng với bất kỳ khoảng bận nào (`start < busyEnd && busyStart < end`). Chạm sát hai phía (`end == busyStart` hoặc `start == busyEnd`) là **hợp lệ**.
- **Đầu vào sai & hiệu năng:** `durationMin <= 0`, không chia hết cho `stepMin`, `stepMin` ngoài `{15, 30, 60}`, `closeTime <= openTime`, `openTime == 24:00`, phần tử `null` → ném `IllegalArgumentException`. Các khoảng bận được lọc theo ngày, sắp xếp và gộp một lần rồi quét tuyến tính (`O(M log M + C)`). Ngày nghỉ hoặc `durationMin >` thời gian mở cửa → trả danh sách rỗng.

Quy tắc endpoint công khai `GET /api/public/venues/{slug}/availability`:
- **Validate (400 ProblemDetail theo từng trường):** `date` đúng định dạng, không ở quá khứ và không vượt quá `maxAdvanceDays` tính theo "hôm nay" tại múi giờ của cụm sân (dùng bean `Clock`); `durationMin` chỉ nhận `60`, `90` hoặc `120` và phải chia hết cho `slotStepMin`; `pitchType` (nếu có) thuộc `FIVE`, `SEVEN`, `ELEVEN`.
- **Truy vấn hàng loạt (không N+1):** nạp toàn bộ `price_rules` của cụm một lần; nạp booking khác `CANCELLED` và `closures` chồng lên `[00:00, 24:00)` cho toàn bộ sân `active` bằng một truy vấn mỗi loại.
- **Loại slot thiếu giá:** nếu `PriceCalculator` báo thiếu quy tắc giá (`PriceNotAvailableException`) thì **loại khung giờ đó khỏi kết quả** vì khách không đặt được.
- **Giữ sân rỗng & ngày nghỉ:** sân `active` không còn khung giờ trống hoặc ngày nghỉ cả ngày vẫn xuất hiện trong `pitches` với `slots: []`. Mốc bắt đầu sớm nhất là `now + minNoticeMin` (`start >= earliestStart`).

## 6. Thiết kế module AI

```
Câu của khách ─► IntentParser (Claude API) ─► JSON { date, startFrom, startTo, durationMin, pitchType }
                        │ validate schema, giá trị hợp lệ, ngày không ở quá khứ
                        ▼
                 SlotCalculator + PriceCalculator ─► danh sách gợi ý (có giá)
```

- `IntentParser` là interface; bản thật gọi Claude API, bản test là stub trả JSON cố định, nên test không tốn tiền.
- Prompt yêu cầu chỉ trả JSON theo schema; backend tự `validate`, không tin đầu ra.
- Rate limit theo IP, timeout 10 giây; lỗi hoặc tắt AI thì trả `503` và frontend quay về form thường.
- API key chỉ ở biến môi trường `ANTHROPIC_API_KEY`.

## 7. Cắt ngang (cross-cutting)

- **Bảo mật**: BCrypt, JWT hết hạn sau 24 giờ, CORS chỉ cho origin của frontend, SĐT khách không trả ra API công khai.
  - **Lấy người dùng hiện tại**: dùng chung một tiện ích `CurrentUser.requireId()` đọc từ `SecurityContextHolder` (claim `sub` của JWT).
  - **Kiểm tra quyền sở hữu cụm sân (chống IDOR)**: dùng chung một thành phần `VenueAccessService.requireOwnedVenue(venueId, currentUserId)` (không tồn tại → `404`, không thuộc sở hữu → `403`). Mọi endpoint `/api/owner/venues/{id}/...` hiện tại (xem/sửa cụm sân, lịch ngày) và sau này (sân, giờ mở cửa, bảng giá, closures, booking thủ công/cố định) bắt buộc đi qua thành phần này.
- **Rate limit & chống lạm dụng (T22)**:
  - Bộ đếm `common.ratelimit.RateLimiter` (thuần Java, nhận `Clock`, dùng thuật toán **fixed-point integer Token Bucket** trên `ConcurrentHashMap`: O(1) bộ nhớ mỗi khóa, hồi mượt không sai số số thực, không khóa toàn cục, dọn khóa hết hạn lười biếng và có trần `app.rate-limit.max-keys = 10000` loại khóa sắp hết hạn trước mà không ném lỗi).
  - Bảng giới hạn cấu hình qua `app.rate-limit.*`:

| Endpoint / Nghiệp vụ | Giới hạn mặc định | Phạm vi khóa | Ghi chú |
|---|---|---|---|
| `POST /api/auth/login` | `5` lần / `15` phút và `20` lần / `15` phút | `(IP, email)` và `IP` | Kiểm tra **trước** mật khẩu; chỉ đếm lần sai; thành công xóa cặp `(IP, email)`, giữ bộ đếm `IP` |
| `POST /api/auth/register` | `5` lần / giờ (`30` ở profile `dev`) | `IP` | `@RateLimited(REGISTER)` qua `RateLimitInterceptor` |
| `POST /api/public/venues/{slug}/bookings` | `20` lần / giờ | `IP` | Tách biệt hoàn toàn với `maxPendingPerPhone` (không gửi `Retry-After`) |
| `GET /api/public/venues/{slug}/availability` | `120` lần / phút | `IP` | Frontend dừng tự làm mới khi gặp `429` đến hết `Retry-After` |
| `GET /api/public/bookings/{token}` & `POST .../cancel` | `30` lần / phút | `IP` | Gộp chung một bộ đếm `BOOKING_TOKEN` |
| AI gợi ý giờ (dự phòng T17) | `30` lần / ngày | `IP` | Khóa cấu hình `app.rate-limit.ai-per-ip-per-day` |

  - **Xác định IP khách (`ClientIpResolver`)**: lấy `request.getRemoteAddr()`. Chỉ khi `remoteAddr` nằm trong `app.rate-limit.trusted-proxies` (`127.0.0.1`, `::1`, `10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`) mới đọc `X-Real-IP` (kiểm tra đúng literal IPv4/IPv6, không tra DNS); không bao giờ tin `X-Forwarded-For`. Trong `frontend/nginx.conf`, khối `location /api/` **ghi đè** `X-Real-IP $remote_addr` và `X-Forwarded-For $remote_addr` (không dùng `$proxy_add_x_forwarded_for`) để chặn khách giả mạo header ở lớp biên. Không ghi log email, SĐT, `cancelToken`; log bị chặn chỉ ghi tên giới hạn + IP đã che (`maskIp`).
  - **Hạn chờ khóa hàng (`app.booking.lock-timeout`, mặc định `3s`)**: ở đầu mọi transaction có khóa hàng (`createPublicBooking`, `createManualBooking`, `updateBookingStatus`, `cancelPublicBooking`, `markBookingSeen`), thực thi `SELECT set_config('lock_timeout', :timeout, true)` (tương đương `SET LOCAL lock_timeout`, bind tham số an toàn). Nếu quá hạn (`SQLState 55P03`), `GlobalExceptionHandler` trả `503 Service Unavailable` (*"Hệ thống đang bận, vui lòng thử lại"* + `Retry-After: 2`), vẫn giữ nguyên `409` cho deadlock/constraint `no_overlapping_bookings` và không che lỗi khác thành `503`.
  - **Giới hạn đã biết**:
    1. Bộ đếm nằm trong bộ nhớ JVM nên chỉ chính xác khi chạy **một** instance backend; nếu scale ngang nhiều instance sau này cần chuyển sang Redis (ví dụ Bucket4j + Redis).
    2. Chưa khóa toàn cục theo SĐT khách trên endpoint đặt công khai vì kẻ xấu có thể cố tình spam để chặn SĐT của người khác (chỉ giới hạn số lượt `CONFIRMED` đang chờ theo `maxPendingPerPhone`).
    3. Khi deploy sau reverse proxy / CDN khác (Cloudflare, AWS ALB, Nginx ngoài...), bắt buộc cấu hình lại `set_real_ip_from` / `real_ip_header` ở nginx và danh sách `app.rate-limit.trusted-proxies` tương ứng nếu không mọi request sẽ cùng mang IP proxy.
- **Lỗi**: một `@RestControllerAdvice` map exception → `ProblemDetail`; bắt `DataIntegrityViolationException` và kiểm tra tên constraint.
- **Thời gian**: inject `Clock` để test được "bây giờ" cố định.
- **Cấu hình**: toàn bộ bí mật qua biến môi trường. Khi dev dùng file `.env` ở thư mục gốc (Docker Compose và Spring Boot đều đọc; mẫu ở `.env.example`, không commit `.env`). Khi deploy đặt biến trên nền tảng hoặc máy chủ. Chỉ MỘT file `.env` ở gốc repo: Vite đọc chung nhờ `envDir: '..'` và chỉ đưa biến `VITE_*` ra trình duyệt (không đặt bí mật dưới tiền tố này). Frontend gọi `/api` bằng đường dẫn tương đối nên không cần biến URL backend.

## 8. Chiến lược test

| Loại | Đối tượng | Công cụ |
|---|---|---|
| Unit | `SlotCalculator`, `PriceCalculator`, validate AI | JUnit 5 |
| Tích hợp | Repository, constraint, API | Spring Boot Test + Testcontainers (PostgreSQL thật) |
| Đồng thời | N request cùng đặt một sân, một giờ → đúng 1 thành công | Testcontainers + `ExecutorService` |
| Bảo mật | Chủ sân A không sửa được booking cụm sân B | MockMvc |

## 9. Thứ tự dựng nền & chạy bằng Docker

### Kiến trúc container (`docker-compose.yml`)
```text
Trình duyệt / Điện thoại
        │
        ▼ (cổng 3000 -> 80, mở LAN để thử trên điện thoại)
  [ frontend: nginx:1.27-alpine ]
        ├── Tệp tĩnh SPA (/assets/* cache immutable, /index.html không cache)
        ├── /bookings/* & /owner/* -> SPA fallback (@spa_private), Referrer-Policy: no-referrer, X-Robots-Tag: noindex, nofollow
        └── /api/* -> reverse proxy tới http://backend:8080 (resolver 127.0.0.11, biến upstream)
                 │
                 ▼ (chỉ bind 127.0.0.1:8080 trên host)
  [ backend: eclipse-temurin:21-jre (non-root) ]
                 │
                 ▼ (chỉ bind 127.0.0.1:5432 trên host)
  [ db: postgres:16 + volume pgdata ]
```
- `restart: unless-stopped` cho cả ba container để tự chạy lại khi bật Docker Desktop.
- `frontend/nginx.conf` dùng `resolver 127.0.0.11 valid=10s ipv6=off` với biến `$backend_upstream` để nginx không lỗi khi backend chưa sẵn sàng và tự phân giải lại IP sau khi `docker compose restart backend`.
- `db` và `backend` chỉ bind `127.0.0.1` trên máy host (giảm bề mặt tấn công mạng LAN). `frontend` mở cổng `3000` để thử trực tiếp trên điện thoại cùng Wi-Fi.
- Chạy chính: `docker compose up -d --build` ở gốc repo (cần `.env` có `JWT_SECRET`). Chạy tay khi dev nóng: `docker compose up -d db`, rồi `.\gradlew.bat bootRun` trong `backend/` và `npm run dev` trong `frontend/`.

### Thứ tự dựng nền (khớp task T01–T06)
1. Ở thư mục gốc repo, chạy `docker compose up -d db` → PostgreSQL chạy.
2. Đặt `V1__init.sql` vào `backend/src/main/resources/db/migration/`, rồi chạy `.\gradlew.bat bootRun` trong thư mục `backend/` để Flyway tạo bảng.
3. Làm `auth` (đăng ký, đăng nhập, JWT) trước, vì mọi API của chủ sân cần nó.
4. Làm `common` (error handler, Clock) cùng lúc, để các module sau dùng chung.

## 10. Việc cần xem lại khi deploy

- **Header `Location` và IP thật sau reverse proxy / CDN ngoài:** `POST /api/owner/venues` hiện tạo header `Location` bằng `ServletUriComponentsBuilder.fromCurrentRequest()`. Ngoài ra, `frontend/nginx.conf` đang ghi đè `X-Real-IP` bằng `$remote_addr` trực tiếp. Khi triển khai sau reverse proxy, load balancer hoặc CDN (Cloudflare, ALB, Nginx lớp ngoài...), cần: (1) cấu hình `server.forward-headers-strategy: framework` (hoặc `native`) và truyền `X-Forwarded-Host`, `X-Forwarded-Proto`, `X-Forwarded-Port` đúng chuẩn, và (2) cập nhật `set_real_ip_from` / `real_ip_header` ở nginx cũng như `app.rate-limit.trusted-proxies` ở backend để lấy đúng IP cuối thay vì IP của proxy/CDN (tránh khóa nhầm toàn bộ người dùng).
- **Rate limit đa instance & tắt debug:** Bảo đảm `RATE_LIMIT_ENABLED=true` (không để `false`) trên môi trường thật; nếu tăng số replica backend phải thay bộ đếm trong bộ nhớ bằng backend dùng chung (Redis).
- **Trả `403 Forbidden` (không phải `404 Not Found`) cho cụm sân thuộc người khác:** `VenueAccessService.requireOwnedVenue` hiện phân biệt rõ cụm sân không tồn tại (`404`) và cụm sân thuộc chủ sân khác (`403`) để thuận tiện debug và phản ánh đúng ngữ nghĩa phân quyền cho người dùng đã đăng nhập. Đánh đổi là API tiết lộ sự tồn tại của `venueId` (dạng số tự tăng). Khi lên production, nếu cần chống dò ID tài nguyên (resource enumeration), cân nhắc chuyển sang trả `404` cho mọi `venueId` không thuộc sở hữu của người gọi hoặc thay bằng định danh khó đoán (UUID / ULID).
