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
│   │   ├── venue/      # cụm sân, GET /api/public/venues/{slug}, GET /api/owner/venues
│   │   ├── pitch/      # sân, giờ mở cửa, khoảng đóng sân (closures)
│   │   ├── pricing/    # bảng giá theo loại sân, thứ trong tuần, khung giờ
│   │   ├── booking/    # lịch đặt sân (GET /api/owner/venues/{id}/bookings?date=YYYY-MM-DD) và khung TODO cho /availability, /bookings
│   │   ├── ai/         # interface IntentParser (khung chờ tích hợp AI)
│   │   └── common/     # @RestControllerAdvice trả lỗi RFC 7807 (ProblemDetail), bean Clock, CORS và OpenAPI
│   └── src/main/resources/
│       ├── application.yml
│       └── db/migration/
│           ├── V1__init.sql      # schema PostgreSQL + constraint no_overlapping_bookings (EXCLUDE USING gist)
│           └── V2__seed_demo.sql # dữ liệu demo (chủ sân, cụm sân san-demo, 3 sân, giờ mở cửa 06:00–24:00, bảng giá và booking mẫu)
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
