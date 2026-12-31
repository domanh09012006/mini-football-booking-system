# Mini Football Booking System (Hệ Thống Đặt Sân Bóng Mini)

Nền tảng đặt sân bóng mini dạng **modular monolith** gồm backend Spring Boot (PostgreSQL + Flyway + Spring Security JWT + Swagger UI) và giao diện React + TypeScript + Tailwind CSS.

> **Trạng thái hiện tại (sau T08–T10):** đã chạy end-to-end từ PostgreSQL, migration Flyway (`V1`–`V3`), xác thực JWT, CRUD cụm sân/sân/giờ mở cửa/closures/bảng giá, `PriceCalculator` (đã hoàn thành, không còn là TODO) và giao diện chủ sân tương ứng. Phần tính khung giờ trống (`SlotCalculator`), endpoint `availability`, tạo booking thật và module AI hiện đang triển khai tiếp / để khung TODO.

## Yêu cầu môi trường

- **Java**: JDK 21 (khớp toolchain trong `backend/build.gradle`)
- **Docker Desktop & Docker Compose**: để chạy PostgreSQL 16 (`docker-compose.yml`) và chạy test Testcontainers
- **Node.js & npm**: Node.js 20+ (để chạy frontend Vite + React)

## Cấu trúc thư mục

```text
mini-football-booking-system/
├── backend/            # Project Spring Boot + Gradle
│   ├── src/main/java/com/example/minifootballbookingsystem/
│   │   ├── auth/       # đăng ký, đăng nhập, JWT, BCrypt, SecurityConfig stateless
│   │   ├── venue/      # cụm sân, CRUD /api/owner/venues, slug-available, VenueAccessService, GET /api/public/venues/{slug}
│   │   ├── pitch/      # sân, giờ mở cửa, khoảng đóng sân (closures)
│   │   ├── pricing/    # bảng giá theo loại sân, thứ trong tuần, khung giờ
│   │   ├── booking/    # lịch đặt sân (GET /api/owner/venues/{id}/bookings?date=YYYY-MM-DD) và khung TODO cho /availability, /bookings
│   │   ├── ai/         # interface IntentParser (khung chờ tích hợp AI)
│   │   └── common/     # @RestControllerAdvice trả lỗi RFC 7807 (ProblemDetail), bean Clock, CORS và OpenAPI
│   └── src/main/resources/
│       ├── application.yml
│       └── db/migration/
│           ├── V1__init.sql      # schema PostgreSQL + constraint no_overlapping_bookings (EXCLUDE USING gist)
│           ├── V2__seed_demo.sql # dữ liệu demo (chủ sân, cụm sân san-demo, 3 sân, giờ mở cửa 06:00–24:00, bảng giá và booking mẫu)
│           └── V3__add_user_phone.sql # bổ sung cột users.phone (nullable, CHECK ^0[0-9]{9}$) và cập nhật SĐT tài khoản demo
├── frontend/           # React + Vite + TypeScript + Tailwind CSS + React Router + TanStack Query
├── docs/               # THIET_KE.md, DESIGN.md, screens.md
├── docker-compose.yml  # PostgreSQL 16 cho môi trường dev
├── .env.example        # Mẫu biến môi trường (sao chép sang .env ở gốc repo)
└── README.md
```

## Cấu hình môi trường (`.env`)

Repo sử dụng **duy nhất MỘT file `.env` ở thư mục gốc** (sao chép từ `.env.example`, **không commit `.env`**):
- **Docker Compose** tự động đọc `.env` ở thư mục gốc.
- **Spring Boot** tự động nạp `../.env` thông qua `spring.config.import` trong `backend/src/main/resources/application.yml` (biến môi trường thật của hệ điều hành vẫn ưu tiên cao hơn).
- **Vite (frontend)** đọc chung file `.env` ở gốc nhờ `envDir: '..'` trong `frontend/vite.config.ts` (chỉ biến có tiền tố `VITE_` được đưa ra trình duyệt).

Sao chép mẫu trên Windows PowerShell (ở thư mục gốc):
```powershell
Copy-Item .env.example .env
```

## Chạy dự án (Windows PowerShell)

### (a) Cách chính: Chạy toàn bộ bằng Docker (không cần cài JDK/Node)

> **Lưu ý trước khi chạy:** Hãy **TẮT** backend và frontend chạy tay (đang giữ cổng `8080` và `5173`) trước khi chạy Docker để tránh đụng cổng.

1. Sao chép `.env.example` thành `.env` ở thư mục gốc và **đổi** `DB_PASSWORD`, `JWT_SECRET` (tối thiểu 32 ký tự):
   ```powershell
   Copy-Item .env.example .env
   ```
2. Build và khởi động toàn bộ hệ thống (`db`, `backend`, `frontend`):
   ```powershell
   docker compose up -d --build
   ```
3. Mở trình duyệt tại **[http://localhost:3000](http://localhost:3000)**:
   - Khách đặt sân: [http://localhost:3000/v/san-demo](http://localhost:3000/v/san-demo)
   - Chủ sân: [http://localhost:3000/owner](http://localhost:3000/owner) (đăng nhập tại `/login`, đăng ký tại `/register`)
   - Tài khoản demo: `demo@sanbong.vn` / `demo1234`
   - Swagger UI (nội bộ máy): [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)

**Vận hành hằng ngày:**
- Nhờ `restart: unless-stopped`, những lần sau bạn chỉ cần **bật Docker Desktop** là cả 3 container tự động chạy lại, **không cần gõ lại lệnh** (trừ khi bạn đã chủ động chạy `docker compose stop` hoặc `docker compose down`).
- Sau khi sửa code backend hoặc frontend, chạy lại: `docker compose up -d --build`.
- Xem log trực tiếp: `docker compose logs -f backend` (hoặc `frontend`, `db`).
- Tạm dừng hệ thống: `docker compose stop`.
- **TUYỆT ĐỐI KHÔNG chạy `docker compose down -v`** nếu muốn giữ dữ liệu database (cờ `-v` sẽ xóa volume `pgdata`).

### (b) Cách phụ: Chạy tay để phát triển có tải lại nóng (hot-reload)

1. Chỉ khởi động PostgreSQL ở thư mục gốc:
   ```powershell
   docker compose up -d db
   ```
2. Chạy Backend (cửa sổ PowerShell thứ nhất):
   ```powershell
   cd backend
   .\gradlew.bat bootRun
   ```
   *(Chạy toàn bộ test tích hợp Testcontainers: `.\gradlew.bat test` trong `backend/`, cần Docker đang bật.)*
3. Chạy Frontend (cửa sổ PowerShell thứ hai):
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
   Truy cập [http://localhost:5173](http://localhost:5173) (Vite tự proxy `/api` sang `http://localhost:8080`). Build production: `npm run build`.

## Tài khoản và URL demo

- **Tài khoản chủ sân demo** (được seed trong `V2__seed_demo.sql`):
  - Email: `demo@sanbong.vn`
  - Mật khẩu: `demo1234`
- **URL giao diện khách đặt sân (Docker)**: [http://localhost:3000/v/san-demo](http://localhost:3000/v/san-demo) *(khi chạy Vite dev: cổng `5173`)*
- **URL quản lý của chủ sân (Docker)**: [http://localhost:3000/owner](http://localhost:3000/owner) (đăng nhập tại `/login`, đăng ký mới tại `/register`)
- **Swagger UI (OpenAPI)**: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)

## Ví dụ gọi API xác thực (Windows PowerShell)

Khi PostgreSQL (`docker compose up -d`) và backend (`cd backend; .\gradlew.bat bootRun`) đang chạy tại `http://localhost:8080`:

```powershell
# 1. Đăng ký tài khoản chủ sân mới (201 Created — hỗ trợ SĐT dạng "0901 234 567", "+84 901 234 567", "(090) 123-4567"...)
$reg = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/auth/register" `
  -ContentType "application/json" `
  -Body '{"email":"chusan@sanbong.vn","password":"matkhau123","phone":"+84 901 234 567"}'
$reg

# 2. Đăng nhập bằng tài khoản demo (200 OK)
$login = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/auth/login" `
  -ContentType "application/json" `
  -Body '{"email":"demo@sanbong.vn","password":"demo1234"}'
$token = $login.accessToken

# 3. Xác thực token & lấy thông tin người dùng hiện tại gồm id, email, role, phone (200 OK)
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/auth/me" `
  -Headers @{ Authorization = "Bearer $token" }
```

## Ví dụ gọi API quản lý cụm sân (T07 — Windows PowerShell)

Sử dụng `$token` nhận được sau khi đăng ký hoặc đăng nhập (chủ sân mới đăng ký):

```powershell
$headers = @{ Authorization = "Bearer $token" }

# 1. Kiểm tra slug có sẵn hay không
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/owner/venues/slug-available?slug=san-hoa-binh" `
  -Headers $headers

# 2. Tạo cụm sân mới (201 Created + header Location)
$createBody = @{
  name    = "Sân Bóng Mini Hòa Bình"
  slug    = "san-hoa-binh"
  address = "25 Hoàng Quốc Việt, Cầu Giấy, Hà Nội"
  phone   = "+84 912 345 678"
} | ConvertTo-Json
$venue = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/owner/venues" `
  -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes($createBody))
$venue

# 3. Lấy danh sách cụm sân của tôi (sắp xếp theo created_at)
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/owner/venues" -Headers $headers

# 4. Xem chi tiết cụm sân của tôi
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/owner/venues/$($venue.id)" -Headers $headers

# 5. Cập nhật thông tin và chính sách cụm sân (slug không thay đổi sau khi tạo)
$updateBody = @{
  name               = "Sân Bóng Hòa Bình (Cơ sở 1)"
  address            = "25B Hoàng Quốc Việt, Cầu Giấy, Hà Nội"
  phone              = "0912 345 679"
  slotStepMin        = 30
  minNoticeMin       = 30
  maxAdvanceDays     = 45
  cancelBeforeHours  = 12
  maxPendingPerPhone = 4
} | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri "http://localhost:8080/api/owner/venues/$($venue.id)" `
  -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes($updateBody))
```

## Ví dụ gọi API quản lý sân, giờ mở cửa và bảo trì (T08–T09 — Windows PowerShell)

Sử dụng `$headers` và `$venue.id` từ bước tạo cụm sân ở trên:

```powershell
# 1. Tạo sân mới (T08 — 201 Created + Location)
$pitchBody = @{ name = "Sân 5A"; type = "FIVE" } | ConvertTo-Json
$pitch = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/pitches" `
  -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes($pitchBody))
$pitch

# 2. Danh sách sân của cụm (sắp theo tên, kèm upcomingBookings)
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/pitches" -Headers $headers

# 3. Cập nhật sân (tên, loại sân, trạng thái bật/tắt)
$pitchUpdate = @{ name = "Sân 5A VIP"; type = "FIVE"; active = $true } | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/pitches/$($pitch.id)" `
  -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes($pitchUpdate))

# 4. Cấu hình giờ mở cửa 7 ngày trong tuần (T09 — hỗ trợ closeTime = "24:00")
$hoursBody = @(
  @{ weekday = 1; closed = $false; openTime = "06:00"; closeTime = "24:00" },
  @{ weekday = 2; closed = $false; openTime = "06:00"; closeTime = "24:00" },
  @{ weekday = 3; closed = $false; openTime = "06:00"; closeTime = "24:00" },
  @{ weekday = 4; closed = $false; openTime = "06:00"; closeTime = "24:00" },
  @{ weekday = 5; closed = $false; openTime = "06:00"; closeTime = "24:00" },
  @{ weekday = 6; closed = $false; openTime = "05:30"; closeTime = "24:00" },
  @{ weekday = 7; closed = $true;  openTime = $null;   closeTime = $null   }
) | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/opening-hours" `
  -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes($hoursBody))

# 5. Đọc lại giờ mở cửa đủ 7 ngày
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/opening-hours" -Headers $headers

# 6. Tạo lịch đóng sân / bảo trì cho một hoặc nhiều sân (ISO-8601 có offset +07:00)
$closureBody = @{
  pitchIds = @($pitch.id)
  startAt  = "2027-01-15T08:00:00+07:00"
  endAt    = "2027-01-15T12:00:00+07:00"
  reason   = "Bảo dưỡng cỏ nhân tạo"
} | ConvertTo-Json
$closureRes = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/closures" `
  -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes($closureBody))
$closureRes

# 7. Danh sách khoảng đóng sân đang hiệu lực (mặc định includePast=false) và xóa khoảng đóng sân (204)
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/closures" -Headers $headers
Invoke-RestMethod -Method Delete -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/closures/$($closureRes.closures[0].id)" -Headers $headers
```

## Ví dụ gọi API bảng giá và xem trước giá (T10 — Windows PowerShell)

```powershell
# 1. Tạo quy tắc giá mới (201 Created + Location; giá bội số 1.000đ, hỗ trợ endTime = "24:00")
$ruleBody = @{
  pitchType    = "FIVE"
  weekdays     = @(1, 2, 3, 4, 5)
  startTime    = "17:00"
  endTime      = "22:00"
  pricePerHour = 500000
  label        = "Giờ cao điểm"
} | ConvertTo-Json
$rule = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/price-rules" `
  -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes($ruleBody))
$rule

# 2. Lấy danh sách quy tắc giá và kiểm tra độ phủ bảng giá so với giờ mở cửa
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/price-rules" -Headers $headers
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/price-rules/coverage" -Headers $headers

# 3. Xem trước giá (price-quote) cho một lượt đặt 90 phút
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/price-quote?pitchType=FIVE&date=2026-12-14&startTime=18:00&durationMin=90" `
  -Headers $headers

# 4. Cập nhật và xóa quy tắc giá (204 No Content)
$ruleUpdate = @{
  pitchType    = "FIVE"
  weekdays     = @(1, 2, 3, 4, 5)
  startTime    = "17:00"
  endTime      = "24:00"
  pricePerHour = 550000
  label        = "Cao điểm & đêm"
} | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/price-rules/$($rule.id)" `
  -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes($ruleUpdate))
Invoke-RestMethod -Method Delete -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/price-rules/$($rule.id)" -Headers $headers
```

## Ví dụ gọi API xem giờ trống công khai (T11 — Windows PowerShell)

Không cần đăng nhập / token. Thay `$date` bằng ngày hợp lệ (từ hôm nay theo giờ Việt Nam đến tối đa `maxAdvanceDays` ngày tới):

```powershell
$date = (Get-Date).AddDays(1).ToString("yyyy-MM-dd")

# 1. Lấy giờ trống kèm giá cho tất cả sân active của cụm san-demo (thời lượng 90 phút)
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/public/venues/san-demo/availability?date=$date&durationMin=90"

# 2. Lọc theo loại sân FIVE
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/public/venues/san-demo/availability?date=$date&durationMin=90&pitchType=FIVE"
```

## Ví dụ gọi API đặt sân công khai (T12 — Windows PowerShell)

Không cần đăng nhập / token. Lấy `pitchId` và `startAt` từ kết quả `availability` ở trên:

```powershell
$date = (Get-Date).AddDays(1).ToString("yyyy-MM-dd")
$bookingBody = @{
  pitchId      = 1
  startAt      = "${date}T18:00:00+07:00"
  durationMin  = 90
  customerName = "Nguyễn Văn An"
  phone        = "0901 234 567"
  teamName     = "FC Phố Cổ"
} | ConvertTo-Json
$booking = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/public/venues/san-demo/bookings" `
  -ContentType "application/json; charset=utf-8" `
  -Body ([System.Text.Encoding]::UTF8.GetBytes($bookingBody))
$booking
```

## Ví dụ gọi API xem và hủy lượt đặt qua mã hủy (T16 — Windows PowerShell)

Không cần đăng nhập / token. Dùng `$booking.cancelToken` từ bước đặt sân ở trên (hoặc token mẫu hợp lệ):

```powershell
# 1. Xem chi tiết lượt đặt và trạng thái có thể hủy (canCancel / cancelBlockedReason)
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/public/bookings/$($booking.cancelToken)"

# 2. Hủy lượt đặt (200 OK; gọi lại lần nữa vẫn trả 200 idempotent)
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/public/bookings/$($booking.cancelToken)/cancel"
```

## Ví dụ gọi API quản lý lượt đặt & tạo lịch thủ công của chủ sân (T18–T19 — Windows PowerShell)

Sử dụng `$token` và `$venue.id` của chủ sân đang đăng nhập:

```powershell
$headers = @{ Authorization = "Bearer $token" }
$today = (Get-Date).ToString("yyyy-MM-dd")

# 1. Lấy danh sách lượt đặt bắt đầu trong ngày (kèm startTime, endTime, seen)
$list = Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/bookings?date=$today" `
  -Headers $headers
$list

# 2. Đếm số lượt đặt chưa xem còn hiệu lực (seen_by_owner = false và end_at > now)
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/bookings/unseen-count" `
  -Headers $headers

# 3. Chủ sân tạo lịch thủ công (nguồn PHONE, seen_by_owner = true, trả cancelToken để gửi khách)
$manualBody = @{
  pitchId      = 1
  startAt      = "${today}T20:00:00+07:00"
  durationMin  = 90
  customerName = "Phạm Văn Bình"
  phone        = "0908 111 222"
  teamName     = "FC Đêm Muộn"
} | ConvertTo-Json
$created = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/owner/venues/$($venue.id)/bookings" `
  -Headers $headers -ContentType "application/json; charset=utf-8" `
  -Body ([System.Text.Encoding]::UTF8.GetBytes($manualBody))
$created

# 4. Đổi trạng thái lượt đặt (CONFIRMED / COMPLETED / NO_SHOW / CANCELLED)
$statusBody = @{ status = "CANCELLED" } | ConvertTo-Json
Invoke-RestMethod -Method Patch -Uri "http://localhost:8080/api/owner/bookings/$($created.id)/status" `
  -Headers $headers -ContentType "application/json; charset=utf-8" `
  -Body ([System.Text.Encoding]::UTF8.GetBytes($statusBody))

# 5. Đánh dấu đã xem (204 No Content, idempotent)
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/owner/bookings/$($created.id)/seen" `
  -Headers $headers
```

> **Ghi chú bảo mật JWT ở Frontend (T06):** Hiện tại access token được lưu trong `localStorage` để đơn giản hóa giai đoạn MVP. Cách này dễ bị ảnh hưởng nếu ứng dụng phát sinh lỗ hổng XSS; khi đưa lên production nên cân nhắc chuyển sang cookie `HttpOnly` + `Secure` + `SameSite=Lax/Strict` (kèm bảo vệ CSRF) và cơ chế refresh token xoay vòng.

## Biến môi trường

Các bí mật và cấu hình môi trường được đọc từ file `.env` ở gốc repo hoặc biến môi trường hệ điều hành (xem `.env.example` và `backend/src/main/resources/application.yml`):

| Biến | Mặc định dev | Mô tả |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/sanbong` | JDBC URL kết nối PostgreSQL (Docker Compose tự đặt host `db`) |
| `SPRING_PROFILES_ACTIVE` | `dev` | Profile Spring Boot (`dev` cho local, `prod` khi deploy thật) |
| `DB_USER` | `sanbong` | Username database |
| `DB_PASSWORD` | `sanbong` | Password database |
| `JWT_SECRET` | bắt buộc trong `.env` (>= 32 ký tự) | Khóa ký JWT HMAC-SHA256 (Docker Compose chặn khởi động nếu thiếu) |
| `CORS_ORIGIN` | `http://localhost:5173` | Origin frontend khi chạy tay bằng Vite (Docker Compose tự đặt `http://localhost:3000`) |
| `RATE_LIMIT_ENABLED` | `true` | Bật/tắt giới hạn tần suất HTTP (`429`); đặt `false` khi cần debug ở local |
| `BOOKING_LOCK_TIMEOUT` | `3s` | Hạn chờ tối đa khi khóa hàng đặt/sửa booking (`app.booking.lock-timeout`) |
| `AI_ENABLED` | `false` | Bật/tắt module AI |
| `ANTHROPIC_API_KEY` | rỗng | API key Claude (chỉ đọc từ env, không commit) |

## Cấu hình chống lạm dụng (Rate Limit) & gỡ chặn khi debug

Backend bật giới hạn tần suất mặc định (`RATE_LIMIT_ENABLED=true`, profile `dev` nới đăng ký lên `30` lần/giờ/IP, profile `test` tắt mặc định trừ `RateLimitIntegrationTest`):
- Đăng nhập sai: `5` lần / `15` phút theo cặp `(IP, email)` và `20` lần / `15` phút theo IP (đăng nhập đúng xóa bộ đếm của cặp, giữ bộ đếm theo IP).
- Đăng ký: `5` lần / giờ (`30` lần / giờ ở profile `dev`).
- Tạo booking công khai (`POST /api/public/venues/{slug}/bookings`): `20` lần / giờ / IP.
- Xem giờ trống (`GET .../availability`): `120` lần / phút / IP.
- Xem / hủy booking qua mã (`GET .../bookings/{token}`, `POST .../cancel`): `30` lần / phút / IP (dùng chung một bộ đếm).

**Cách tắt tạm thời hoặc gỡ chặn khi cần debug ở máy local:**
- Thêm `RATE_LIMIT_ENABLED=false` (hoặc `app.rate-limit.enabled=false` khi chạy tay bằng `bootRun`) vào file `.env` ở gốc repo, rồi khởi động lại backend (`docker compose up -d` hoặc chạy lại `bootRun`).
- Nếu lỡ tự khóa tài khoản/IP khi thử tay: chờ hết thời gian trong header `Retry-After`, dùng địa chỉ email khác (nếu chưa chạm ngưỡng `20` theo IP), hoặc khởi động lại container `backend` (vì bộ đếm nằm trong bộ nhớ). Nhớ đặt lại `RATE_LIMIT_ENABLED=true` sau khi kiểm tra xong.
