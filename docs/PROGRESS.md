# Báo cáo kiểm tra tiến độ dự án (28/12/2026)

- **Thời điểm kiểm tra:** Thứ Hai 28/12/2026
- **Nhánh & commit:** `master` @ `111e67f` (khớp `origin/master`, 0 file chưa commit)
- **Phạm vi:** Chỉ đọc, chạy kiểm tra và báo cáo (không sửa code, không sửa migration, không đụng `docs/STATUS.md`, không commit, không dùng trình duyệt tự động).

---

## 1. Trạng thái kỹ thuật (Phần 1)

- **Git:**
  - `git branch --show-current`: `master`
  - `git status --short`: sạch (0 file chưa commit; `Quản_lý_dự_án_Đặt_sân_bóng.xlsx` đã được `.gitignore` bỏ qua).
  - `git status -sb`: `## master...origin/master` (trước 0, sau 0 commit so với `origin/master`).
  - `git log --oneline -20` (toàn bộ 14 commit hiện có):
    - `111e67f` docs: add AGENTS.md, update HANDOFF and STATUS
    - `a4edb29` fix(frontend): unsaved-changes guard on logout and venue switch, Vietnam date for schedule
    - `4df9194` fix(pricing): validate price-quote input and add missing tests
    - `8d7fb62` chore: ignore xlsx planning files
    - `7c0cf90` feat(frontend): pitch, opening hours and pricing management pages
    - `1e8c17b` docs: API tables, 24:00 convention, pricing rules
    - `64f4f91` feat(backend): pitches, opening hours, closures, price rules and PriceCalculator
    - `d8b19ec` feat(frontend): venue creation and settings pages with QR code
    - `521a2e8` docs: add deployment checklist and update design notes
    - `aef4722` test(venue): split ownership, slug and phone validation tests
    - `902dd6e` chore: stop tracking tsbuildinfo build cache
    - `bd2a43b` feat(frontend): login and register pages, owner layout
    - `54943b7` feat(backend): auth with phone, owner venue CRUD with ownership checks
    - `ba26428` base-line
- **Backend (`.\gradlew.bat test --rerun-tasks`):**
  - **Blocker môi trường:** **Docker Desktop đang TẮT** (`docker ps` báo `open //./pipe/dockerDesktopLinuxEngine: The system cannot find the file specified`).
  - **Kết quả chạy thực tế ngày 28/12/2026:** **103 test chạy — 43 unit PASS, 60 integration FAIL** (`BUILD FAILED in 33s`). Toàn bộ 60 lỗi đều là `IllegalStateException at DockerClientProviderStrategy.java:274` do không kết nối được Docker daemon cho Testcontainers (không phải lỗi logic code):
    - **Unit test thuần (43/43 PASS):** `JwtServiceTest` (3/3, `0.780s`), `TimeOfDayTest` (10/10, `0.121s`), `PhoneNumbersTest` (17/17, `0.082s`), `PriceCalculatorTest` (13/13, `0.118s`).
    - **Integration test Testcontainers (60/60 FAIL do Docker tắt):** `MiniFootballBookingSystemApplicationTests` (3), `AuthIntegrationTest` (10), `OwnerVenueIntegrationTest` (11), `OwnerPitchIntegrationTest` (11), `OwnerOpeningHoursAndClosuresIntegrationTest` (10), `OwnerPriceRuleIntegrationTest` (15).
  - *(Lưu ý: lần chạy trước ở commit `111e67f` ngày 21/12 khi Docker bật đã đạt 103/103 PASS; không có thay đổi code nào từ đó đến nay, nhưng cần bật Docker chạy lại để xác nhận live hôm nay.)*
- **Frontend (`npm run build`):** **PASS** (`tsc -b && vite build`, 286 modules, `4.09s`, `dist/assets/index-BXURyFA1.js 662.05 kB`).
- **Migration (`backend/src/main/resources/db/migration/`):** 3 file — `V1__init.sql`, `V2__seed_demo.sql` (tạo ở `ba26428`), `V3__add_user_phone.sql` (tạo ở `54943b7`). Xác nhận qua `git log --oneline --stat`: **không file nào bị sửa sau khi tạo**.

---

## 2. Đối chiếu tiến độ T01 đến T26 (Phần 2)

Tổng hợp: **10 XONG / 7 DỞ DANG / 7 CHƯA LÀM / 2 KHÔNG XÁC ĐỊNH** (tổng 26 task).

| Task | Tuần / Giờ | Trạng thái | Bằng chứng | Phần còn thiếu |
|---|---|---|---|---|
| **T01** | T1 · 3h | **XONG** | `backend/build.gradle`, `frontend/package.json`, `frontend/vite.config.ts`, `.env.example`, commit `ba26428` | Không |
| **T02** | T1 · 3h | **XONG** | `docker-compose.yml`, `V1__init.sql`, `V2__seed_demo.sql`, `MiniFootballBookingSystemApplicationTests` | Cần bật Docker để chạy lại IT hôm nay |
| **T03** | T1 · 3h | **XONG** | `docs/THIET_KE.md`, `docs/DESIGN.md`, `docs/screens.md` (20 màn hình Stitch A1–A6, B1–B10) | Không |
| **T04** | T1 · 3h | **KHÔNG XÁC ĐỊNH** | Không thể kiểm chứng việc phỏng vấn 3–5 chủ sân từ mã nguồn | Cần bạn tự xác nhận |
| **T05** | T1 · 4h | **XONG** | `auth/{controller,service,dto,security}`, `V3__add_user_phone.sql`, `PhoneNumbers`, `JwtServiceTest` (3 PASS), `PhoneNumbersTest` (17 PASS), `AuthIntegrationTest` (10 test — PASS 21/12) | Cần bật Docker xác nhận lại 10 IT |
| **T06** | T1 · 4h | **XONG** | `AuthPage.tsx`, `LoginPage.tsx`, `RegisterPage.tsx`, `AuthContext.tsx`, `ProtectedRoute.tsx`, `OwnerLayout.tsx`, `npm run build` PASS | Chưa có unit test frontend (chưa cài Vitest) |
| **T07** | T2 · 3h | **XONG** | `OwnerVenueController.java`, `VenueService.java`, `VenueAccessService.java`, `OwnerVenueCreatePage.tsx`, `OwnerSettingsPage.tsx`, `OwnerVenueIntegrationTest` (11 test — PASS 21/12) | Cần bật Docker xác nhận lại 11 IT |
| **T08** | T2 · 2h | **XONG** | `OwnerPitchController.java`, `PitchService.java`, `OwnerPitchesPage.tsx`, `OwnerPitchIntegrationTest` (11 test — PASS 21/12) | Test biên phụ: trùng tên khác hoa thường khi `PUT` |
| **T09** | T2 · 3h | **XONG** | `TimeOfDay.java`, `TimeOfDayUserType.java`, `OwnerOpeningHourController.java`, `OwnerClosureController.java`, `OwnerOpeningHoursPage.tsx`, `TimeOfDayTest` (10 PASS), `OwnerOpeningHoursAndClosuresIntegrationTest` (10 test — PASS 21/12) | Vài test biên phụ (`open > close`, `reason > 200`) |
| **T10** | T2 · 3h | **XONG** | `pricing/calculator/{PriceCalculator,PriceCoverage,...}`, `OwnerPriceRuleController.java`, `PriceRuleService.java`, `OwnerPricingPage.tsx`, `PriceCalculatorTest` (13 PASS), `OwnerPriceRuleIntegrationTest` (15 test — PASS 21/12) | Không (lỗi CAO `price-quote` đã sửa ở `4df9194`) |
| **T11** | T2 · 4h | **CHƯA LÀM** | Không có package `booking/calculator` hay lớp `SlotCalculator`; `AvailabilityService.java:39-40` còn ném `UnsupportedOperationException` | Toàn bộ hàm thuần `SlotCalculator` và unit test biên |
| **T12** | T2 · 3h | **DỞ DANG** | Khung `PublicBookingController.java:42-63`, DTO `AvailabilityResponse`/`CreatePublicBooking*`, `Booking.java`, `GlobalExceptionHandler.java:177-178` bắt `no_overlapping_bookings` → 409 | `AvailabilityService.java:39` và `BookingService.java:67` còn ném `UnsupportedOperationException`; thiếu logic availability, tạo booking, tính giá bằng `PriceCalculator`, kiểm tra mở cửa/closures/notice/maxPending và IT |
| **T13** | T2 · 2h | **CHƯA LÀM** | Chỉ có test tuần tự constraint ở `MiniFootballBookingSystemApplicationTests.java:102-140`; các test đồng thời hiện có chỉ dành cho slug/sân/bảng giá | Test đồng thời đa luồng (`ExecutorService` + Testcontainers) cho booking (N request cùng sân/giờ, đúng 1 trả 201 và N-1 trả 409) |
| **T14** | T3 · 2h | **XONG** | `PublicVenueController.java:27-31`, `VenueService.java:71-104`, `PublicVenueResponse.java` (không lộ `ownerId`, lọc sân `active = true`, giờ `"HH:mm"` gồm `"24:00"`); đã test ở `MiniFootballBookingSystemApplicationTests`, `OwnerVenueIntegrationTest`, `OwnerPitchIntegrationTest`, `OwnerPriceRuleIntegrationTest` | Không (đã hoàn thành sớm) |
| **T15** | T3 · 6h | **DỞ DANG** | `PublicVenuePage.tsx` mới là trang giữ chỗ (tên, địa chỉ, nút gọi, chính sách, 404); `api/publicVenue.ts:74` & `hooks/usePublicVenue.ts:13` còn bản mock chưa dùng (chưa gắn `VITE_USE_MOCK`) | Toàn bộ UI đặt sân A1/A3/A6: dải 7 ngày, chip loại sân/thời lượng, giờ trống thật kèm giá, bảng giá thu gọn, bottom sheet đặt sân, xử lý lỗi 409 |
| **T16** | T3 · 3h | **CHƯA LÀM** | Chưa có route `/bookings/:cancelToken` trong `App.tsx`, chưa có endpoint `GET /api/public/bookings/{cancelToken}` và `POST /api/public/bookings/{cancelToken}/cancel` | 2 endpoint xem/hủy theo `cancelToken` (kiểm tra hạn hủy) + UI A4 (đặt thành công) và A5 (xem/hủy, hết hạn hủy) |
| **T17** | T3 · 3h | **DỞ DANG** | Có interface khung `ai/IntentParser.java:10-13` (có `TODO`), `ai/dto/ParsedBookingIntent.java:10-16` và cấu hình `app.ai.*` (`application.yml:38-41`) | `ClaudeIntentParser`, stub test, validate ý định, tích hợp `SlotCalculator` + `PriceCalculator`, endpoint `POST /api/public/venues/{slug}/ai/suggest`, fallback 503 |
| **T18** | T3 · 4h | **DỞ DANG** | `OwnerBookingController.java:32-39` (`GET /api/owner/venues/{id}/bookings?date=`), `BookingService.java:35-45`, `OwnerSchedulePage.tsx` (lưới 06:00–24:00 bước 30p theo cột sân thật, giờ VN, chọn ngày, màu trạng thái) | Drawer chi tiết B3, endpoint & nút đổi trạng thái (`PATCH /api/owner/bookings/{id}/status`), đánh dấu đã xem (`POST /api/owner/bookings/{id}/seen`) + badge lượt đặt mới, bấm ô trống mở modal tạo lịch, bản mobile B2 |
| **T19** | T3 · 2h | **CHƯA LÀM** | Chưa có `POST /api/owner/venues/{id}/bookings` và chưa có modal B4 | Endpoint tạo booking thủ công (`source=PHONE`) + modal B4 + test |
| **T20** | T4 · 4h | **CHƯA LÀM** | Có `docker-compose.yml` dev và `JwtService.java:30` kiểm tra độ dài ≥ 32 byte | Chưa có `Dockerfile` backend/frontend, chưa có `application-prod.yml`, chưa chặn `JWT_SECRET` mặc định ở `prod`, chưa tách seed `V2`/`V3:4` khỏi `prod`, chưa cấu hình Nginx/HTTPS/`forward-headers-strategy` và deploy |
| **T21** | T4 · 4h | **DỞ DANG** | Đã có bảng `booking_series` (`V1__init.sql:79-83`), entity `BookingSeries.java`, `BookingSeriesRepository.java` | Service + endpoint `POST /api/owner/venues/{id}/booking-series`, kiểm tra tuần trùng, UI công tắc "Lặp lại hàng tuần" B4, test tích hợp |
| **T22** | T4 · 3h | **DỞ DANG** | Đã có `RateLimitExceededException.java`, handler 429 (`GlobalExceptionHandler.java:191-194`), config `app.rate-limit.*` (`application.yml:35-37`), test IDOR T07–T10 + 1 test 403 GET booking (`MiniFootballBookingSystemApplicationTests.java:186-190`) | Bộ đếm/filter rate limit thực tế (booking, AI, login) + bộ test IDOR đầy đủ cho booking/status/seen/series |
| **T23** | T4 · 2h | **CHƯA LÀM** | Không có UI AI trong `PublicVenuePage.tsx` | Ô gõ câu tự nhiên A1, kết quả 3 gợi ý AI và lỗi fallback "Dùng form thường" A2 |
| **T24** | T4 · 2h | **KHÔNG XÁC ĐỊNH** | Không thể kiểm chứng từ code (và luồng đặt sân + deploy chưa xong để dùng thử) | Triển khai & cho chủ sân dùng thử thực tế |
| **T25** | T4 · 2h | **CHƯA LÀM** | Chưa đến giai đoạn hoàn thiện tổng thể (T06–T10 đã có responsive/loading/error tốt) | Rà lỗi, tối ưu mobile 390px và loading/lỗi cho T15–T23 |
| **T26** | T4 · 3h | **DỞ DANG** | `README.md` đã có hướng dẫn chạy local, `.env`, tài khoản demo và ví dụ API tới T10 | Cập nhật README cho phần còn lại (xóa dòng TODO `PriceCalculator` ở `README.md:5`, thêm deploy/URL thật) và quay video demo |

---

## 3. Sức khỏe mã nguồn (Phần 3)

### 3.1. Danh sách `TODO`, `FIXME`, `mock`, `@Disabled`, `UnsupportedOperationException`, `@ts-ignore`, `any`
- **`backend/src/main`:**
  - `ai/IntentParser.java:8` — `TODO: Implement Claude API integration and stub implementations in the AI module phase.`
  - `booking/controller/PublicBookingController.java:24,40,43,54,57` — chú thích & `@Operation` `[TODO]` cho 2 endpoint `availability` và `POST bookings`.
  - `booking/service/AvailabilityService.java:31,39-40` — ném `UnsupportedOperationException("TODO: Chưa cài đặt SlotCalculator và PriceCalculator cho endpoint availability")`.
  - `booking/service/BookingService.java:63,67-68` — ném `UnsupportedOperationException("TODO: Chưa cài đặt logic tạo booking công khai (THIET_KE.md mục 5)")`.
  - `common/exception/GlobalExceptionHandler.java:196-197` — handler chuyển `UnsupportedOperationException` sang HTTP `501`.
- **`backend/src/test`:** không có `TODO`, `FIXME`, `@Disabled`, `UnsupportedOperationException`.
- **`frontend/src`:**
  - `api/publicVenue.ts:3,4,45,69,74,91,101,115` — hàm mock `estimateMockPrice` và `getAvailability` (có `TODO` dòng 69, không gắn cờ `VITE_USE_MOCK`, hiện không được import ở trang nào).
  - `hooks/usePublicVenue.ts:13,23` — hook `useMockAvailability` (`queryKey: ['mock-availability', ...]`).
  - `types/api.ts:129,137,141,144,147,148,152` — kiểu `AvailableSlotMock`, `PitchAvailabilityMock`, `AvailabilityMockResult`, `mockCode`.
- **Xác nhận:** **0 `FIXME`**, **0 `@Disabled`**, **0 `@ts-ignore` / `@ts-expect-error` / `@ts-nocheck`**, **0 `any`**, **0 `VITE_USE_MOCK`**.

### 3.2. Bảng đối chiếu endpoint với `docs/THIET_KE.md`
**Không có endpoint nào có trong code mà thiếu trong `docs/THIET_KE.md`.**

| Nhóm | Method | Đường dẫn | Trạng thái code | Có trong `THIET_KE.md` |
|---|---|---|---|---|
| Public | GET | `/api/public/venues/{slug}` | Chạy thật | Có |
| Public | GET | `/api/public/venues/{slug}/availability` | Giữ chỗ (501) | Có |
| Public | POST | `/api/public/venues/{slug}/bookings` | Giữ chỗ (501) | Có |
| Public | GET | `/api/public/bookings/{cancelToken}` | Chưa có | Có |
| Public | POST | `/api/public/bookings/{cancelToken}/cancel` | Chưa có | Có |
| Public | POST | `/api/public/venues/{slug}/ai/suggest` | Chưa có | Có |
| Owner | GET | `/api/owner/venues` | Chạy thật | Có |
| Owner | POST | `/api/owner/venues` | Chạy thật | Có |
| Owner | GET | `/api/owner/venues/slug-available` | Chạy thật | Có |
| Owner | GET | `/api/owner/venues/{id}` | Chạy thật | Có |
| Owner | PUT | `/api/owner/venues/{id}` | Chạy thật | Có |
| Owner | GET | `/api/owner/venues/{venueId}/pitches` | Chạy thật | Có |
| Owner | POST | `/api/owner/venues/{venueId}/pitches` | Chạy thật | Có |
| Owner | PUT | `/api/owner/venues/{venueId}/pitches/{pitchId}` | Chạy thật | Có |
| Owner | GET | `/api/owner/venues/{venueId}/opening-hours` | Chạy thật | Có |
| Owner | PUT | `/api/owner/venues/{venueId}/opening-hours` | Chạy thật | Có |
| Owner | GET | `/api/owner/venues/{venueId}/price-rules` | Chạy thật | Có |
| Owner | POST | `/api/owner/venues/{venueId}/price-rules` | Chạy thật | Có |
| Owner | PUT | `/api/owner/venues/{venueId}/price-rules/{ruleId}` | Chạy thật | Có |
| Owner | DELETE | `/api/owner/venues/{venueId}/price-rules/{ruleId}` | Chạy thật | Có |
| Owner | GET | `/api/owner/venues/{venueId}/price-rules/coverage` | Chạy thật | Có |
| Owner | GET | `/api/owner/venues/{venueId}/price-quote` | Chạy thật | Có |
| Owner | GET | `/api/owner/venues/{venueId}/closures` | Chạy thật | Có |
| Owner | POST | `/api/owner/venues/{venueId}/closures` | Chạy thật | Có |
| Owner | DELETE | `/api/owner/venues/{venueId}/closures/{closureId}` | Chạy thật | Có |
| Owner | GET | `/api/owner/venues/{id}/bookings` | Chạy thật | Có |
| Owner | POST | `/api/owner/venues/{id}/bookings` | Chưa có | Có |
| Owner | POST | `/api/owner/venues/{id}/booking-series` | Chưa có | Có |
| Owner | PATCH | `/api/owner/bookings/{id}/status` | Chưa có | Có |
| Owner | POST | `/api/owner/bookings/{id}/seen` | Chưa có | Có |

*(Ngoài ra có 3 endpoint xác thực `/api/auth/register`, `/api/auth/login`, `/api/auth/me` đều chạy thật và khớp `docs/THIET_KE.md`.)*

### 3.3. Đối chiếu `HANDOFF.md` với code thực tế
- `HANDOFF.md:1`: còn ghi ngày `21/12/2026`.
- `HANDOFF.md:6`: gộp **T04** vào mục "Đã xong và đã commit/push" dù T04 (phỏng vấn chủ sân) không xác minh được từ code.
- `HANDOFF.md:14`: ghi các mục treo sau audit T08–T10 *"đang chờ commit"*, nhưng thực tế đã commit và push ở `8d7fb62`, `4df9194`, `a4edb29`, `111e67f`.
- `HANDOFF.md:25`: chưa phản ánh rằng **T14** đã xong và phần đọc cơ bản của **T18** (`GET /bookings`, lưới `OwnerSchedulePage`) đã có sẵn.
- `HANDOFF.md:36`: ghi sai mã task *"rate limit đăng nhập (T21)"* — đúng theo kế hoạch là **T22** (T21 là lịch cố định hàng tuần).

### 3.4. Quét bí mật
- Đã chạy `git grep -n -I -E "password\s*[:=]|api[_-]?key|secret|sk-[A-Za-z0-9]" -- ":!frontend/package-lock.json"`.
- **Kết quả: 0 bí mật thật.** Chỉ có tên biến môi trường/mặc định dev trong `application.yml:11,31,40`, chuỗi kiểm thử trong `AuthIntegrationTest.java:380` và `JwtServiceTest.java:36,51,59`, tên field form frontend (`auth.ts`, `AuthPage.tsx`, `schemas/auth.ts`), và văn bản quy tắc (`AGENTS.md:30`).

### 3.5. Dữ liệu demo (`V2` và `V3`)
- `application.yml:18-19` chỉ cấu hình `spring.flyway.enabled: true` không phân profile và chưa có `application-prod.yml`.
- **`V2__seed_demo.sql` và dòng `UPDATE` tài khoản demo ở `V3__add_user_phone.sql:4` hiện vẫn nạp ở MỌI profile** (chưa tách riêng cho `dev`).

---

## 4. Khối lượng còn lại & Đường găng (Phần 4)

### 4.1. Ước tính giờ còn lại
- **XONG (10 task):** `T01` (3h), `T02` (3h), `T03` (3h), `T05` (4h), `T06` (4h), `T07` (3h), `T08` (2h), `T09` (3h), `T10` (3h), `T14` (2h) = **30.0h đã hoàn tất**.
- **DỞ DANG (7 task, tổng gốc 26.0h → còn lại ~20.0h):**
  - `T12` (3h): đã có controller/DTO/exception handler, chưa có logic chính & IT → ước lượng còn **85% = 2.5h**.
  - `T15` (6h): mới có trang giữ chỗ và chính sách, chưa có UI đặt sân chính → còn **85% = 5.0h**.
  - `T17` (3h): mới có interface `IntentParser`, DTO và config → còn **85% = 2.5h**.
  - `T18` (4h): đã có `GET /bookings` và lưới cơ bản trên `OwnerSchedulePage`, thiếu drawer B3, status/seen, badge mới và mobile B2 → còn **50% = 2.0h**.
  - `T21` (4h): mới có bảng + entity + repo `BookingSeries` → còn **90% = 3.5h**.
  - `T22` (3h): mới có exception 429, config và một phần test IDOR → còn **85% = 2.5h**.
  - `T26` (3h): README đã viết tới T10, thiếu phần còn lại và video demo → còn **65% = 2.0h**.
- **CHƯA LÀM (7 task):** `T11` (4h), `T13` (2h), `T16` (3h), `T19` (2h), `T20` (4h), `T23` (2h), `T25` (2h) = **19.0h**.
- **KHÔNG XÁC ĐỊNH (2 task):** `T04` (3h, tuần 1 — giả định đã làm ngoài code nên không cộng vào giờ còn lại), `T24` (2h, tuần 4 — vẫn cần thực hiện sau khi deploy).
- **Tổng giờ còn lại (gồm T24):** `20.0 + 19.0 + 2.0 =` **41.0 giờ** *(nếu tính cả T04: **44.0 giờ**; nếu chỉ tính code/deploy chưa tính T24: **39.0 giờ**)*.

### 4.2. Công suất làm việc (28/12/2026 → 08/01/2027, T2–T6, trừ lễ 01/01/2027)
- **Tuần 3 (28, 29, 30, 31/12):** **4 ngày × 4h = 16.0h**.
- **Tuần 4 (04, 05, 06, 07, 08/01):** **5 ngày × 4h = 20.0h**.
- **Tổng công suất:** **9 ngày = 36.0 giờ**.
- **Đánh giá:** **THIẾU 5.0 giờ** *(thiếu 8.0 giờ nếu T04 chưa làm)*.

### 4.3. Đường găng (Critical Path)
- **Luồng khách & deploy (dài nhất):** `T11 → T12 → (T13, T15) → T16 → T20 → T24 → T25 → T26`.
- **Luồng chủ sân:** `T12 → T18 → T19 → T21`.
- **Luồng AI:** `T11 + T12 → T17 → T23`.

### 4.4. Đề xuất thứ tự làm tuần này (28–31/12, 16h)
- **Thứ Hai 28/12 (4h):** Bật Docker xác nhận lại 103/103 test xanh + hoàn thành **T11** (`SlotCalculator` + unit test biên).
- **Thứ Ba 29/12 (4h):** Hoàn thành **T12** (~2.5h: `availability` + tạo booking 409 + `PriceCalculator`) + **T13** (~1.5–2h: test đồng thời booking).
- **Thứ Tư 30/12 (4h):** **T15** phần chính (4h/5h: dải 7 ngày, chip loại sân/thời lượng, giờ trống + giá thật, bottom sheet đặt sân, xử lý 409).
- **Thứ Năm 31/12 (4h):** Hoàn tất **T15** (~1h) + **T16** (~3h: API + UI xem/hủy bằng `cancelToken`).

### 4.5. Task có thể cắt nếu cần (kèm hậu quả)
1. **T17 + T23 (AI gợi ý giờ — tiết kiệm 4.5h):** Mất tính năng gõ câu tự nhiên gợi ý giờ; khách vẫn đặt sân đầy đủ qua form thường (đúng fallback `AI_ENABLED=false`). Cắt 2 task này đưa khối lượng còn lại từ `41.0h` xuống **`36.5h`**, gần khít công suất `36.0h`.
2. **T21 (Lịch cố định hàng tuần — tiết kiệm 3.5h):** Chủ sân phải nhập thủ công từng buổi lẻ qua **T19** thay vì tạo chuỗi N tuần cùng lúc.
3. **Thu gọn T24 (từ 2h xuống 1h):** Giảm số vòng dùng thử thực tế với chủ sân, tăng rủi ro sót lỗi UX nhỏ ngoài đời.

---

## 5. Lệch so với kế hoạch, rủi ro mới thấy & việc cần làm tay

### Điểm lệch so với kế hoạch
- **Làm sớm / ngoài kế hoạch gốc:** bổ sung SĐT đăng ký chủ sân (`V3__add_user_phone.sql`), làm xong sớm **T14**, dựng sẵn nửa đầu **T18** (`GET /bookings` + lưới lịch cơ bản), hoàn thiện 20 màn hình Stitch chi tiết và 1 vòng audit/sửa lỗi sau T08–T10.
- **Trễ so với kế hoạch gốc:** **T11, T12, T13** (lẽ ra xong hết tuần 2, hạn 25/12) đang tràn sang đầu tuần 3.

### Rủi ro mới thấy
1. **Thiếu 5.0 giờ công suất** trước hạn 08/01/2027 (chưa có vùng đệm sửa lỗi khi deploy hoặc phản hồi từ T24).
2. **Docker Desktop đang tắt** khiến chưa kiểm chứng live 60 integration test ở lần kiểm tra 28/12.
3. **An toàn production (`T20`):** `V2__seed_demo.sql` và `V3__add_user_phone.sql:4` đang nạp ở mọi profile; `application.yml:31` có `JWT_SECRET` mặc định dev (chưa có cấu hình `prod` chặn giá trị mặc định); chưa tắt/bảo vệ Swagger UI.
4. **Rate limit (`T22`):** mới có exception và config, chưa có filter thực thi cho booking, AI và đăng nhập.
5. **Lệch nhỏ ở code chờ dùng:** `ai/dto/ParsedBookingIntent.java:12-13` còn dùng `LocalTime` (không biểu diễn được `24:00`); `api/publicVenue.ts:45-115` và `hooks/usePublicVenue.ts:13` còn helper mock chưa gắn cờ `VITE_USE_MOCK`.
6. **Tài liệu lệch nhẹ:** `HANDOFF.md` chưa cập nhật commit `111e67f` và ghi nhầm mã `T21` thay cho `T22`; `README.md:5` vẫn ghi `PriceCalculator` là TODO.

### Việc bạn cần làm tay
1. Bật **Docker Desktop** và chạy `cd backend; .\gradlew.bat test --rerun-tasks` để xác nhận lại 103/103 test xanh.
2. Xác nhận **T04** (phỏng vấn 3–5 chủ sân) đã hoàn thành hay chưa.
3. Quyết định ngay hôm nay (28/12): **bù thêm 5 giờ** hoặc **tạm cắt T17 + T23 (AI)** để đảm bảo kịp mốc cốt lõi + deploy `08/01/2027`.
4. Ở phiên kế tiếp (khi sửa tài liệu), cập nhật lại các chỗ lạc hậu trong `HANDOFF.md` và `README.md:5`.
