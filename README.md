# Mini Football Booking System (Hệ Thống Đặt Sân Bóng Mini)

Nền tảng đặt sân bóng mini dạng **modular monolith** gồm backend Spring Boot (PostgreSQL + Flyway + Spring Security JWT + Swagger UI) và giao diện React + TypeScript + Tailwind CSS.

> **Trạng thái hiện tại (Base / MVP Foundation):** đã chạy end-to-end từ PostgreSQL, migration Flyway (`V1__init.sql`, `V2__seed_demo.sql`), xác thực JWT, các API đọc dữ liệu thật và giao diện cho khách/chủ sân. Phần tính khung giờ trống (`SlotCalculator`), tính giá (`PriceCalculator`), tạo booking thật và module AI hiện đang để khung TODO / dữ liệu mô phỏng (mock).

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

## Hướng dẫn chạy local (Windows PowerShell)

### 1. Khởi động PostgreSQL (chạy ở thư mục gốc)

```powershell
docker compose up -d
```

Kiểm tra container `db` (PostgreSQL 16, database `sanbong`, user/password mặc định `sanbong`/`sanbong`) đã healthy.

### 2. Chạy Backend (Spring Boot)

```powershell
cd backend
.\gradlew.bat bootRun
```

*(Trên Linux/macOS: `./gradlew bootRun` trong thư mục `backend/`.)*

Backend chạy tại `http://localhost:8080`. Flyway tự động chạy `V1__init.sql` và `V2__seed_demo.sql`.

Chạy build và toàn bộ test (yêu cầu Docker đang bật cho Testcontainers):
```powershell
cd backend
.\gradlew.bat clean build
```

### 3. Chạy Frontend (React + Vite)

```powershell
cd frontend
npm install
npm run dev
```

Frontend chạy tại `http://localhost:5173` và tự động proxy `/api` sang `http://localhost:8080`.

Build bản production cho frontend:
```powershell
cd frontend
npm run build
```

## Tài khoản và URL demo

- **Tài khoản chủ sân demo** (được seed trong `V2__seed_demo.sql`):
  - Email: `demo@sanbong.vn`
  - Mật khẩu: `demo1234`
- **URL giao diện khách đặt sân**: [http://localhost:5173/v/san-demo](http://localhost:5173/v/san-demo)
- **URL quản lý của chủ sân**: [http://localhost:5173/owner](http://localhost:5173/owner) (đăng nhập tại `/login`, đăng ký mới tại `/register`)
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

> **Ghi chú bảo mật JWT ở Frontend (T06):** Hiện tại access token được lưu trong `localStorage` để đơn giản hóa giai đoạn MVP. Cách này dễ bị ảnh hưởng nếu ứng dụng phát sinh lỗ hổng XSS; khi đưa lên production nên cân nhắc chuyển sang cookie `HttpOnly` + `Secure` + `SameSite=Lax/Strict` (kèm bảo vệ CSRF) và cơ chế refresh token xoay vòng.

## Biến môi trường

Các bí mật và cấu hình môi trường được đọc từ file `.env` ở gốc repo hoặc biến môi trường hệ điều hành (xem `.env.example` và `backend/src/main/resources/application.yml`):

| Biến | Mặc định dev | Mô tả |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/sanbong` | JDBC URL kết nối PostgreSQL |
| `DB_USER` | `sanbong` | Username database |
| `DB_PASSWORD` | `sanbong` | Password database |
| `JWT_SECRET` | giá trị dev (>= 32 ký tự) | Khóa ký JWT HMAC-SHA256 (bắt buộc đổi trên môi trường thật) |
| `CORS_ORIGIN` | `http://localhost:5173` | Origin frontend được phép gọi API |
| `AI_ENABLED` | `false` | Bật/tắt module AI |
| `ANTHROPIC_API_KEY` | rỗng | API key Claude (chỉ đọc từ env, không commit) |
