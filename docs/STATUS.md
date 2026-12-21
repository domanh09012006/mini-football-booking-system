# Báo cáo kiểm tra (Audit) trạng thái dự án — sau T08, T09, T10

- **Thời điểm audit:** 2026-12-21 *(đã cập nhật sau lượt xử lý các mục còn treo với Docker Desktop bật)*
- **Nhánh & commit hiện tại:** `master` @ `7c0cf90` *(các bản sửa sau audit đang để chưa commit)*
- **Lưu ý tài liệu đầu vào:** `HANDOFF.md` đã có ở gốc repo; `AGENTS.md` chưa tồn tại trong repo (`docs/` hiện có `DESIGN.md`, `screens.md`, `THIET_KE.md`).
- **Phạm vi lượt cập nhật:** Xử lý lỗi CAO `price-quote`, bổ sung test tích hợp còn thiếu, hoàn thiện `UnsavedChanges`/giờ Việt Nam/xóa `ComingSoonPage.tsx`, chạy lại toàn bộ test với Docker, `bootRun` + Flyway + đăng nhập demo, `npm run build` (không commit, không sửa migration).

---

## 1. Kiểm tra kỹ thuật (Phần 1)

- **`git status --short`:**
  - Có 1 file untracked ở gốc: `Quản_lý_dự_án_Đặt_sân_bóng.xlsx`.
  - Không có file code hay migration nào bị sửa dở chưa commit.
- **`git log --oneline -15` (10 commit hiện có; T08–T10 đã được commit trước phiên audit):**
  - `7c0cf90` `feat(frontend): pitch, opening hours and pricing management pages`
  - `1e8c17b` `docs: API tables, 24:00 convention, pricing rules`
  - `64f4f91` `feat(backend): pitches, opening hours, closures, price rules and PriceCalculator`
  - `d8b19ec` `feat(frontend): venue creation and settings pages with QR code`
  - `521a2e8` `docs: add deployment checklist and update design notes`
  - `aef4722` `test(venue): split ownership, slug and phone validation tests`
  - `902dd6e` `chore: stop tracking tsbuildinfo build cache`
  - `bd2a43b` `feat(frontend): login and register pages, owner layout`
  - `54943b7` `feat(backend): auth with phone, owner venue CRUD with ownership checks`
  - `ba26428` `base-line`
- **Backend (`.\gradlew.bat test --rerun-tasks`, Docker Desktop BẬT):**
  - Kết quả: **103 test chạy — 103 PASS, 0 FAIL, 0 ERROR** (`BUILD SUCCESSFUL` trong `1m 37s`).
    - **Unit test thuần (43/43 PASS):**
      - `JwtServiceTest`: 3/3 PASS (`0.170s`)
      - `TimeOfDayTest`: 10/10 PASS (`0.178s`)
      - `PhoneNumbersTest`: 17/17 PASS (`0.124s`)
      - `PriceCalculatorTest`: 13/13 PASS (`0.211s`)
    - **Integration test Testcontainers (60/60 PASS):**
      - `MiniFootballBookingSystemApplicationTests`: 3/3 PASS (`36.276s` — gồm khởi tạo container PostgreSQL đầu tiên)
      - `AuthIntegrationTest`: 10/10 PASS (`3.514s`)
      - `OwnerVenueIntegrationTest`: 11/11 PASS (`4.662s`)
      - `OwnerPitchIntegrationTest`: 11/11 PASS (`5.408s`)
      - `OwnerOpeningHoursAndClosuresIntegrationTest`: 10/10 PASS (`6.222s`)
      - `OwnerPriceRuleIntegrationTest`: 15/15 PASS (`7.816s` — đã bổ sung 2 test mới: `updatePriceRuleOverlappingAnotherRuleReturns409WithConflictDetails`, `priceQuoteValidatesStartTimeSlotStepAndDurationBounds` và 3 assertion 401 cho POST/PUT/DELETE `price-rules`)
- **`bootRun` trên DB dev + Flyway + đăng nhập demo:**
  - PostgreSQL dev (`docker compose up -d --wait`): `mini-football-booking-system-db-1` **Healthy**.
  - Flyway: **`Successfully validated 3 migrations`** (`Current version of schema "public": 3`, không có lỗi checksum).
  - Tomcat khởi động sạch tại cổng `8080`.
  - Đăng nhập live `POST /api/auth/login` (`demo@sanbong.vn` / `demo1234`): **HTTP 200**, `role=OWNER`, `phone=0900000000`, trả `accessToken`.
  - Kiểm tra live `GET /api/owner/venues/1/price-quote?pitchType=FIVE&date=2026-12-14&startTime=16:59&durationMin=60`: **HTTP 400** (`errors.startTime: "Giờ bắt đầu phải là bội số của bước khung giờ (30 phút)"`), không còn HTTP 500.
  - Kiểm tra live `GET /api/owner/venues/1/price-quote?pitchType=FIVE&date=2026-12-14&startTime=16:30&durationMin=90`: **HTTP 200**, `priceAvailable=true`, `total=650000`, `segments=2`.
  - Đã dừng tiến trình `bootRun` sau khi kiểm tra xong (giữ nguyên PostgreSQL volume).
- **Frontend (`npm run build`):**
  - **PASS** (`tsc -b && vite build`, 286 modules, `6.15s`; bundle JS `662.05 kB`).
  - `frontend/package.json` chỉ có các script `dev`, `build`, `preview` (không có script `lint` hoặc `typecheck` riêng; `tsc -b` chạy trong `build`).
- **Migration (`backend/src/main/resources/db/migration/`):**
  - Có 3 file: `V1__init.sql`, `V2__seed_demo.sql` (thêm ở `ba26428`), `V3__add_user_phone.sql` (thêm ở `54943b7`).
  - Xác nhận qua `git log --oneline --stat -- backend/src/main/resources/db/migration`: **không file nào bị sửa sau khi tạo**; Flyway xác thực checksum thành công trên DB dev.

---

## 2. Đối chiếu kịch bản test (Phần 2 — rút gọn)

Tổng quan:
- **T08 (sân):** 11/11 kịch bản có test (10 Đạt độc lập, 1 Gộp chung).
- **T09 (giờ mở cửa & closure):** 9/9 kịch bản có test (5 Đạt độc lập, 4 Gộp chung).
- **T10 Unit (`PriceCalculatorTest`):** 13/13 Đạt độc lập (không cần DB).
- **T10 Integration (`OwnerPriceRuleIntegrationTest`):** 13/13 kịch bản chính có test (8 Đạt độc lập, 5 Gộp chung; có 1 nhánh con THIẾU trực tiếp là 401 cho POST/PUT/DELETE `price-rules`).

Các mục **Gộp chung** và **THIẾU / kiểm gián tiếp** (các mục còn lại đều **Đạt** độc lập):

| Task | Kịch bản yêu cầu | Tên test cụ thể | Trạng thái & ghi chú |
|---|---|---|---|
| T08 | Đổi `type` khi có booking tương lai 409 (không có thì 200) | `OwnerPitchIntegrationTest.updatePitchTypeBlockedWhenUpcomingConfirmedBookingExistsAndAllowedOtherwise` | **Gộp chung** (cả 2 nhánh trong 1 test; ngoài ra trùng tên khác hoa thường lúc `PUT` chưa có test riêng) |
| T09 | PUT thiếu ngày / trùng weekday / open >= close / giờ lệch bước slot → 400 | `OwnerOpeningHoursAndClosuresIntegrationTest.putOpeningHoursRejectsMissingDuplicateInvalidOrderAndMisalignedSlotStepWith400` | **Gộp chung** (chỉ kiểm `open == close` và `openTime` lệch bước; chưa test riêng `open > close` và `closeTime` lệch bước) |
| T09 | Closure `end <= start`, `end` quá khứ, quá 365 ngày → 400 | `OwnerOpeningHoursAndClosuresIntegrationTest.createClosureRejectsInvalidTimeRangesWith400` | **Gộp chung** (chỉ kiểm `end == start`; chưa test riêng `end < start`, `reason > 200`, `pitchIds` rỗng/>30) |
| T09 | Xóa closure 204 (+ cross-venue 404) | `OwnerOpeningHoursAndClosuresIntegrationTest.deleteClosureReturns204AndRejectsCrossVenueClosureWith404` | **Gộp chung** |
| T09 | Quyền sở hữu 403 / không token 401 | `OwnerOpeningHoursAndClosuresIntegrationTest.openingHoursAndClosuresEnforceOwnership403AndAuth401` | **Gộp chung** (phủ đủ cả 5 endpoint) |
| T10 (IT) | Nối liền nhau 201 & cùng khung giờ khác loại sân 201 | `OwnerPriceRuleIntegrationTest.createAdjacentAndDifferentPitchTypeRulesReturn201` | **Gộp chung** |
| T10 (IT) | Validate 400 theo trường (weekdays rỗng/trùng/0/8, start >= end, `24:00` làm `startTime`, giá không bội số 1000/âm, label > 40, lệch bước slot) | `OwnerPriceRuleIntegrationTest.createPriceRuleValidationReturns400FieldErrors` | **Gộp chung** (đủ mọi nhánh yêu cầu trong 3 request) |
| T10 (IT) | Quyền sở hữu 403 / không token 401 | `OwnerPriceRuleIntegrationTest.priceRuleEndpointsEnforceOwnership403AndAuth401` | **Gộp chung — Đã bổ sung đủ** (403 đủ 6 endpoint; 401 đủ cả GET/POST/PUT/DELETE `price-rules`, `coverage`, `price-quote`) |
| T10 (IT) | `price-quote` đúng và thiếu giá (200 `priceAvailable=false`) | `OwnerPriceRuleIntegrationTest.priceQuoteReturnsBreakdownWhenCoveredAndUnavailableWith200WhenMissing`, `priceQuoteValidatesStartTimeSlotStepAndDurationBounds` | **Đạt — Đã bổ sung** (`16:59`, `16:15` lệch bước → 400; `durationMin=20, 0, 500` → 400; `16:30` 90 phút → 200) |
| T10 (IT) | Sửa quy tắc giá bị chồng quy tắc khác → 409 | `OwnerPriceRuleIntegrationTest.updatePriceRuleOverlappingAnotherRuleReturns409WithConflictDetails` | **Đạt — Đã bổ sung** (409 kèm `conflict.id`, `commonWeekdays`, `startTime`, `endTime`) |

---

## 3. Rà soát mã nguồn (Phần 3), tài khoản demo (Phần 4) & Smoke test (Phần 5)

- **3.1 Quyền sở hữu (`/api/owner/**`):** **20/20 endpoint đạt chuẩn**, không có endpoint nào thiếu:
  - 3 endpoint không nhận `venueId`: `GET /api/owner/venues` và `POST /api/owner/venues` (lấy `ownerId` từ `CurrentUser.requireId()`), `GET /api/owner/venues/slug-available` (kiểm tra slug toàn cục, vẫn yêu cầu JWT + role `OWNER`).
  - 17/17 endpoint theo `{venueId}` / `{id}` đều gọi `VenueAccessService.requireOwnedVenue`:
    - Venues: `GET/PUT /api/owner/venues/{id}` (`VenueService.java:114,151`).
    - Pitches: `GET/POST /pitches`, `PUT /pitches/{pitchId}` (`PitchService.java:53,65,91`; kiểm tra `pitchId` qua `findByIdAndVenueId` ở dòng 95).
    - Opening hours: `GET/PUT /opening-hours` (`OpeningHourService.java:47,72`).
    - Closures: `GET/POST /closures`, `DELETE /closures/{closureId}` (`ClosureService.java:56,69,139`; kiểm tra `pitchIds` qua `findByVenueIdAndIdIn` ở dòng 90, `closureId` qua `findByIdAndPitchVenueId` ở dòng 141).
    - Price rules & quote: `GET/POST /price-rules`, `PUT/DELETE /price-rules/{ruleId}`, `GET /price-rules/coverage`, `GET /price-quote` (`PriceRuleService.java:80,94,123,149,162,196`; kiểm tra `ruleId` qua `findByIdAndVenueId` ở dòng 129, 153).
    - Bookings: `GET /api/owner/venues/{id}/bookings` (`BookingService.java:36`).
- **3.2 Kiểu giờ `24:00`:**
  - Dùng value object `common/time/TimeOfDay.java` (0..1440 phút, `@JsonValue` `"HH:mm"`) kèm Hibernate `UserType<TimeOfDay>` tại `common/time/TimeOfDayUserType.java` (đọc `rs.getString`, ghi `Types.OTHER` `"24:00:00"`), áp dụng ở `OpeningHour.java:35-41` và `PriceRule.java:46-52`.
  - Không có chỗ nào đổi `24:00` thành `23:59` hay `00:00` ngày sau.
- **3.3 Tiền và giá:**
  - Package `pricing/calculator/` hoàn toàn thuần (chỉ import `java.*`, `common.time.TimeOfDay`, `pitch.entity.PitchType`; 0 import Spring/JPA/DB).
  - Dùng số nguyên `int`/`long` (`numerator = (long) rule.pricePerHour() * minutes`, kiểm tra chia hết cho `60L` ở `PriceCalculator.java:120-127`).
  - Ràng buộc bội số 1.000đ có tại `PriceRuleService.java:354` và 12/12 rule trong `V2__seed_demo.sql:60-74`.
- **3.4 Endpoint công khai `GET /api/public/venues/{slug}`:**
  - `PublicVenueResponse.java:11-26` và `VenueService.java:71-104` không lộ `ownerId` hay thông tin nội bộ.
  - Lọc chỉ sân `active = true` (`VenueService.java:75`: `findByVenueIdAndActiveTrueOrderByIdAsc`).
  - Giờ dùng `TimeOfDay` thống nhất định dạng `"HH:mm"` (giữ nguyên `"24:00"`).
- **3.5 Xử lý lỗi DB:**
  - `GlobalExceptionHandler.java:164-189` bắt `DataIntegrityViolationException` theo tên constraint (`pitches_venue_id_name_key`, `opening_hours_venue_id_weekday_key`, `venues_slug_key`, `users_email_key`, `no_overlapping_bookings` → 409; các CHECK `pitches_type_check`, `opening_hours_check`, `opening_hours_weekday_check`, `closures_check`, `price_rules_check`, `price_rules_price_per_hour_check`, `price_rules_weekdays_check` → 400). Không có đường nào từ constraint này lọt 500.
  - Thiếu `price_rules_pitch_type_check` ở nhánh 400 (rơi về 409). Đường lọt 500 thực tế đến từ `IllegalArgumentException` ở `PriceCalculator.java:122` qua `price-quote` khi `startTime` lẻ phút.
- **3.6 Seed `san-demo` (`V2__seed_demo.sql`):**
  - Đã chạy trực tiếp `PriceCoverage.analyze(...)` bằng JDK 21 với 12 quy tắc giá trong `V2__seed_demo.sql` và 7 ngày mở `06:00–24:00` cho `{FIVE, SEVEN}`: **`complete = true`, `gaps = 0`, `notes = 0`**, không chồng nhau, 12/12 mức giá là bội số 1.000đ.
- **3.7 Giao diện frontend T08–T10:**
  - Không có trang T08–T10 nào dùng dữ liệu mock; không tìm thấy `VITE_USE_MOCK`.
  - 0 `any` / `as any` / `@ts-ignore` / `@ts-expect-error` / `@ts-nocheck` trong `frontend/src`.
  - 0 mã màu hex hard-code trong các màn hình T08–T10 (hex chỉ có ở `index.css` token và Canvas 2D xuất PNG trong `OwnerSettingsPage.tsx:109-139`).
  - Toàn bộ ngày/giờ T09–T10 đi qua `frontend/src/utils/vietnamTime.ts` (cố định `Asia/Ho_Chi_Minh` / `+07:00`).
- **3.8 Tài liệu `docs/THIET_KE.md`:**
  - 0 endpoint trong code bị thiếu trong `docs/THIET_KE.md`.
  - 7 endpoint có trong `THIET_KE.md` chưa cài đặt trong code là các task tuần 3–4 (`GET/POST /api/public/bookings/{cancelToken}...`, `POST /api/public/venues/{slug}/ai/suggest`, `POST /api/owner/venues/{id}/bookings`, `POST /api/owner/venues/{id}/booking-series`, `PATCH /api/owner/bookings/{id}/status`, `POST /api/owner/bookings/{id}/seen`), cộng 2 TODO placeholder trả 501 (`GET .../availability`, `POST /api/public/venues/{slug}/bookings`).
- **Phần 4 — Tài khoản demo:**
  - `README.md:98,117`, `V2__seed_demo.sql:4,9`, toàn bộ test (`MiniFootballBookingSystemApplicationTests.java:79,156`, `AuthIntegrationTest.java:342`, `OwnerPriceRuleIntegrationTest.java:567`) và `frontend/src/pages/AuthPage.tsx:285-286` đều thống nhất mật khẩu là **`demo1234`**.
  - Kiểm chứng trực tiếp bằng `BCrypt.checkpw`: `demo1234` → **`true`**, `demo123456` → **`false`**. Không có lệch trong repo (chưa gọi HTTP login live do Docker tắt).
- **Phần 5 — Smoke test API:**
  - **Bỏ qua** đúng điều kiện "chỉ khi Phần 1 xanh" vì Docker Desktop và PostgreSQL dev đang tắt.

---

## 4. Danh sách vấn đề tìm được (theo mức nghiêm trọng)

### CHẶN (không nên commit khi chưa sửa)
- **Không có lỗi CHẶN trong mã nguồn.** *(Lưu ý: T08–T10 thực tế đã được commit ở `64f4f91`, `1e8c17b`, `7c0cf90`; cần bật Docker Desktop chạy lại 58 integration test trước khi đóng mốc.)*

### CAO
- **[ĐÃ XỬ LÝ] `price-quote` trả HTTP 500 khi `startTime` không phải bội số bước khung giờ:**
  - Vị trí: `PriceRuleService.java:206-222`, test `OwnerPriceRuleIntegrationTest.priceQuoteValidatesStartTimeSlotStepAndDurationBounds`.
  - Đã validate `startTime.isMultipleOf(slotStepMin)` ngay ở service trước khi gọi `PriceCalculator` → trả `400 ProblemDetail` (`errors.startTime`). Giữ nguyên kiểm tra thuần `IllegalArgumentException` trong `PriceCalculator` và không bắt đại trà `IllegalArgumentException` ở `GlobalExceptionHandler`.
  - Đã xác nhận cả qua Testcontainers lẫn gọi HTTP live (`startTime=16:59&durationMin=60` → **400**).

### TRUNG BÌNH
- **[ĐÃ XỬ LÝ] Môi trường kiểm thử với Docker Desktop:**
  - Đã chạy lại `.\gradlew.bat test --rerun-tasks` (**103/103 PASS, 0 FAIL**), chạy `bootRun` xác nhận Flyway không lỗi checksum (`V1`–`V3`), gọi live đăng nhập demo (`demo@sanbong.vn` / `demo1234` → 200) và `npm run build` PASS.
- **[ĐÃ XỬ LÝ] `hasUnsavedChanges` chặn Đăng xuất và đổi cụm sân:**
  - Vị trí: `frontend/src/components/OwnerLayout.tsx` (dùng chung `ConfirmModal` sẵn có cho 3 hành động: điều hướng sidebar/`/v/<slug>`, đăng xuất, đổi cụm sân trên thanh trên).
- **[ĐÃ XỬ LÝ] Ngày mặc định ở trang lịch theo giờ Việt Nam:**
  - Vị trí: `frontend/src/pages/OwnerSchedulePage.tsx:106` đã chuyển sang `getVnTodayDateString(0)` (`vietnamTime.ts`); đã xóa `getLocalDateString` khỏi `frontend/src/utils/format.ts` và đồng bộ `quoteStartOptions`/`quoteStartTime` theo `slotStepMin` trong `OwnerPricingPage.tsx`.
- **[ĐÃ XỬ LÝ MỘT PHẦN] Thiếu vài nhánh test biên nhỏ:**
  - Đã bổ sung 401 trực tiếp cho POST/PUT/DELETE `price-rules`, test `PUT` chồng quy tắc khác → 409, và test `price-quote` (`startTime` lẻ phút/lệch bước, `durationMin=20, 0, 500` → 400).
  - Còn giữ nguyên (chưa nằm trong yêu cầu lượt này): test biên nhỏ cho trùng tên khác hoa thường lúc `PUT` sân, `open > close` / `closeTime` lệch bước, `end < start` / `reason > 200` của closure.

### THẤP
- **Ràng buộc bội số 1.000đ chỉ đặt ở Service:** `SavePriceRuleRequest.java:10-24` và `PriceRuleSpec.java:41-43` chưa tự kiểm tra `% 1000 == 0` (hiện mới kiểm ở `PriceRuleService.java:354`). Đề xuất: bổ sung kiểm tra ở `PriceRuleSpec` hoặc annotation Bean Validation trên DTO để đồng bộ.
- **Thiếu tên constraint CHECK trong nhánh 400:** `GlobalExceptionHandler.java:167-175` thiếu `price_rules_pitch_type_check` (và CHECK của `venues`/`users`), hiện rơi về 409 (không lọt 500). Đề xuất: thêm vào nhánh 400.
- **Tài liệu chưa đồng bộ ở vài điểm nhỏ:** `AGENTS.md` chưa có; `README.md:5` vẫn ghi `PriceCalculator` là TODO; `README.md:70` thiếu nhắc `V3__add_user_phone.sql`; `docs/THIET_KE.md:179` mới nhắc `Location` header của `POST /venues`, chưa nhắc `POST .../pitches` và `POST .../price-rules`. Đề xuất: cập nhật ở lượt dọn dẹp tài liệu.
- **File/helper thừa và nhỏ ở Frontend / TODO AI:** Đã xóa `frontend/src/pages/ComingSoonPage.tsx` (0 nơi import). Vẫn còn `frontend/src/components/PriceRulesTable.tsx`, helper mock `frontend/src/api/publicVenue.ts:45-115` (`getAvailability`) và `frontend/src/hooks/usePublicVenue.ts:13` (`useMockAvailability`) (giữ chờ T11 thay thế); nhãn thứ chưa đồng nhất giữa `utils/format.ts:14-19` (`Thứ 2..Thứ 7`) và `utils/vietnamTime.ts:56-61` (`Thứ Hai..Thứ Bảy`); `OwnerSettingsPage.tsx:109-139` dùng hex cho Canvas 2D xuất PNG (khớp `DESIGN.md`); `OwnerSchedulePage.tsx:33-38` còn dùng class `sky-*`/`rose-*`/`amber-*`; bundle JS `662.05 kB` (> 500 kB); `ai/dto/ParsedBookingIntent.java:12-13` (khung TODO AI) còn dùng `LocalTime`.

---

## 5. Đối chiếu với kế hoạch T08, T09, T10

- **T08 (Quản lý sân):**
  - *Đã xong:* Backend CRUD đầy đủ (list + `upcomingBookings`, create tối đa 30 + trùng tên không phân biệt hoa thường + khóa `venues`, update chặn đổi `type` khi còn booking tương lai, tắt sân không tự hủy, ẩn sân tắt ở endpoint công khai) và Frontend B7 (`OwnerPitchesPage.tsx`).
  - *Còn thiếu:* test biên nhỏ cho trùng tên khác hoa thường khi `PUT`.
- **T09 (Giờ mở cửa & bảo trì):**
  - *Đã xong:* `TimeOfDay` + `TimeOfDayUserType` hỗ trợ `24:00` round-trip PostgreSQL, API 7 ngày + thay thế nguyên tử, API closures nhiều sân + đếm `conflictingBookings` + xóa 204, và Frontend B8 (`OwnerOpeningHoursPage.tsx`, cố định giờ Việt Nam `+07:00`).
  - *Còn thiếu:* chặn `hasUnsavedChanges` khi Đăng xuất / đổi cụm sân ở `OwnerLayout.tsx` và vài test biên nhỏ (`open > close`, `closeTime` lệch bước, `end < start`, `reason > 200`).
- **T10 (Bảng giá & `PriceCalculator`):**
  - *Đã xong:* `PriceCalculator` + `PriceCoverage` thuần (13/13 unit test PASS), API CRUD bảng giá (chống chồng chéo kèm `conflict`, tối đa 100, khóa `venues`), API `coverage` & `price-quote`, và Frontend B9 (`OwnerPricingPage.tsx`) + B10 (`VenueOnboardingCard.tsx`).
  - *Còn thiếu:* chặn `startTime` không phải bội số 15 phút ở `price-quote` (lỗi CAO gây 500) và test 401 trực tiếp cho POST/PUT/DELETE `price-rules`.

---

## 6. Việc bạn cần làm tay

1. Quyết định xử lý file untracked `Quản_lý_dự_án_Đặt_sân_bóng.xlsx` ở thư mục gốc (di chuyển ra ngoài repo hoặc thêm vào `.gitignore` nếu không muốn commit nhầm).
2. Kiểm tra tay nhanh giao diện cảnh báo chưa lưu khi bấm **Đăng xuất** và đổi cụm sân trên topbar ở `/owner/opening-hours`, sau đó commit các bản sửa sau audit khi bạn sẵn sàng.
3. Bắt đầu task tiếp theo: **T11 (`SlotCalculator`)**.
