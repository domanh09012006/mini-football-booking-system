# AGENTS.md: quy tắc làm việc cho dự án mini-football-booking-system

Nguồn quy tắc duy nhất cho mọi AI coding agent làm việc trên repo này (Antigravity, Codex hoặc công cụ khác). Không tạo file quy tắc trùng lặp (`GEMINI.md`, rule rời...). Repo này là PUBLIC.

## 1. Sản phẩm
Hệ thống đặt sân bóng mini cho NHIỀU chủ sân. Mỗi chủ sân có cụm sân (venue) riêng với link `/v/<slug>`. Khách đặt sân KHÔNG cần tài khoản (chỉ tên, SĐT, tên đội). Chỉ có một loại tài khoản: chủ sân (`OWNER`). Giao diện 100% tiếng Việt.
Lộ trình: tài khoản và cụm sân → sân, giờ mở cửa, bảng giá → tính giờ trống, tính giá, chống trùng sân → trang đặt sân cho khách, lưới lịch chủ sân → lịch cố định hàng tuần, AI gợi ý giờ, bảo mật, deploy.

## 2. Stack và cấu trúc
- `backend/`: Spring Boot 4, Java 21, Gradle, PostgreSQL 16, Flyway, Spring Security (JWT). Base package `com.example.minifootballbookingsystem` (không đổi). Package: auth, venue, pitch, pricing, booking, ai, common.
- `frontend/`: React + Vite + TypeScript, Tailwind, React Router, TanStack Query, React Hook Form + zod.
- `docs/`: THIET_KE.md (kiến trúc, API, quy ước), DESIGN.md (design system), screens.md (màn hình Stitch).
- Một file `.env` duy nhất ở GỐC repo (mẫu `.env.example`); Docker Compose, Spring (`../.env`) và Vite (`envDir: '..'`) cùng đọc.

## 3. Quy trình tiếp nhận công việc (bắt buộc đầu mỗi phiên)
1. Đọc AGENTS.md (file này), rồi `HANDOFF.md` (trạng thái, checkpoint, bước kế tiếp).
2. Đọc `docs/THIET_KE.md` và đúng các file liên quan task hiện tại.
3. Chạy `git status --short`; có thay đổi chưa commit thì xem `git diff`.
4. Đối chiếu HANDOFF.md với code thực tế. Lệch nhau thì CODE là nguồn sự thật; ghi lại chỗ lệch.
5. Tiếp tục từ checkpoint gần nhất. KHÔNG làm lại phần đã xong trừ khi có lỗi thật hoặc tôi yêu cầu.
6. Sau mỗi checkpoint quan trọng, cập nhật HANDOFF.md ngắn gọn (bullet): đã xong, đang dở, bước kế tiếp, quyết định mới, điểm nghi ngờ. Không ghi bí mật vào đó.

## 4. Quy tắc bắt buộc
1. Không `git commit`, `git push`, `git reset --hard` hay deploy khi tôi chưa yêu cầu rõ. Không dùng `git add .` hay `git add -A`.
2. KHÔNG sửa migration Flyway đã có. Đổi schema thì tạo migration mới với số kế tiếp.
3. Trước khi code: kiểm tra hiện trạng, liệt kê cái đã có và cái thiếu, chỉ làm phần thiếu hoặc sai. Không refactor, đổi kiến trúc, schema, API hay UI ngoài phạm vi prompt. Không ghi đè thay đổi chưa commit mà chưa xem `git diff`.
4. Khi prompt có điểm DỪNG, phải dừng và chờ tôi xác nhận.
5. Không thêm thư viện mới (Gradle hoặc npm) nếu prompt không cho phép; cần thì hỏi trước.
6. Không đổi base package, phiên bản Java hay Spring Boot.
7. Không bao giờ ghi bí mật (mật khẩu thật, JWT secret, API key, `.env`) vào code, tài liệu, log hay commit, và không in giá trị bí mật ra màn hình.
8. Không dùng trình duyệt tự động trừ khi tôi yêu cầu; tôi kiểm tra giao diện bằng tay.
9. Mỗi giai đoạn phải build được và test xanh trước khi sang giai đoạn sau. Chỉ báo xong khi test, build thực sự chạy PASS; thiếu môi trường (ví dụ Docker tắt) thì báo rõ blocker, không giả lập kết quả.
10. Báo cáo cuối: file đã tạo/sửa, quyết định đáng chú ý, điểm nghi ngờ, việc tôi cần làm tay.

## 5. Lệnh (Windows PowerShell)
- Cách chính (Docker toàn bộ hệ thống): `docker compose up -d --build` (ở gốc), truy cập `http://localhost:3000`. Xem log: `docker compose logs -f backend`. Dừng tạm: `docker compose stop`. KHÔNG chạy `docker compose down -v` khi chưa được phép (mất dữ liệu dev).
- Cách phụ (chạy tay có hot-reload): chỉ bật DB bằng `docker compose up -d db`, rồi backend `Set-Location backend; .\gradlew.bat bootRun` | test: `.\gradlew.bat test` (cần Docker cho Testcontainers); frontend `Set-Location frontend; npm run dev` | build: `npm run build`.
- Không tạo tài khoản hay dữ liệu rác trong database dev; dọn dữ liệu thử sau khi kiểm tra.

## 6. Nghiệp vụ cốt lõi
- Multi-tenant: mỗi chủ sân chỉ thấy và sửa dữ liệu của cụm sân mình. Slug cụm sân khóa sau khi tạo, tránh danh sách slug dành riêng.
- Đặt trùng sân bị chặn bởi exclusion constraint của PostgreSQL (theo từng sân, bỏ qua booking đã hủy). Code chỉ kiểm tra sớm để báo lỗi thân thiện; lỗi trùng trả 409.
- Giá lưu theo từng lượt đặt (`bookings.price`) lúc tạo, nên đổi bảng giá sau này không làm đổi lượt đã đặt.
- Trạng thái lượt đặt: CONFIRMED, COMPLETED, NO_SHOW, CANCELLED. Nguồn: ONLINE, PHONE, AI.
- Sân và cụm sân chưa có chức năng xóa (tắt sân thay cho xóa).

## 7. Quy ước backend
- Controller mỏng; nghiệp vụ ở service. Dùng DTO riêng, không trả entity, không nhận id/owner từ body.
- Mọi endpoint `/api/owner/venues/{venueId}/...` PHẢI gọi `VenueAccessService.requireOwnedVenue` (không tồn tại 404, không phải của mình 403). Tài nguyên con phải thuộc đúng venueId trong URL, nếu không trả 404.
- Lỗi trả ProblemDetail (RFC 7807), thông báo tiếng Việt, lỗi validate kèm danh sách theo từng trường. Lỗi UNIQUE/CHECK của DB phải được bắt và trả 400/409 có nghĩa, không để lọt 500. Giữ định dạng lỗi chung qua `GlobalExceptionHandler`.
- Thời gian: `Instant`/`TIMESTAMPTZ` (UTC), dùng bean `Clock`, không dùng `java.util.Date`. Múi giờ cụm sân mặc định `Asia/Ho_Chi_Minh`.
- Giờ trong ngày dùng kiểu chung hỗ trợ `24:00` (chỉ hợp lệ cho giờ kết thúc, không biến thành 23:59). Xem quy ước trong docs/THIET_KE.md.
- Tiền là số nguyên VND (`INT`), không dùng số thực; giá mỗi giờ là bội số của 1.000.
- Số điện thoại: chuẩn hóa bằng `PhoneNumbers.normalize` và `@ValidVietnamPhone` (dạng `0xxxxxxxxx`); không log số điện thoại.
- Logic cốt lõi (tính giờ trống, tính giá) là hàm thuần, không phụ thuộc Spring/DB, có unit test các trường hợp biên.
- Test tích hợp dùng Testcontainers. Mỗi tính năng có test cho: thành công, validate, quyền sở hữu (403/404/401), và trường hợp đồng thời nếu liên quan.
- Endpoint công khai mới phải có giới hạn tần suất (app.rate-limit.*) và test 429; endpoint /api/owner mới phải qua test phủ route.
- Mật khẩu BCrypt; không log mật khẩu, hash hay token. JWT chỉ chứa thông tin tối thiểu.

## 8. Quy ước frontend
- Gọi API bằng đường dẫn tương đối `/api/...` (proxy dev sang `localhost:8080`).
- Chỉ biến `VITE_*` được dùng ở frontend; không đặt bí mật dưới tiền tố này; không đổi `envPrefix`.
- Màu, font, bo góc lấy từ design tokens Tailwind theo docs/DESIGN.md, không hard-code màu rải rác. Bám thiết kế Stitch (docs/screens.md).
- Chữ giao diện tiếng Việt có dấu, ngắn gọn, thân thiện; không lộ lỗi kỹ thuật hay stack trace ra UI. Tiền định dạng `300.000đ`, giờ 24 giờ, thời gian hiển thị theo giờ Việt Nam (+07:00) bất kể múi giờ trình duyệt.
- Form dùng React Hook Form + zod, lỗi dưới từng ô, ánh xạ lỗi 400 từ server về đúng ô. Mọi màn hình có trạng thái loading, rỗng, lỗi.
- Component nhỏ tự viết, không dùng thư viện UI nặng. Responsive từ 390px; truy cập được (label, focus rõ, Esc đóng modal).
- Tính năng chưa có backend thì dùng dữ liệu giả có cờ `VITE_USE_MOCK` và ghi `// TODO`, không giả mạo gây hiểu nhầm.

## 9. Quy trình Git (khi tôi yêu cầu)
- Trước khi commit: `git status --short`, chắc `.env` không bị stage, quét diff không chứa bí mật; add theo đường dẫn cụ thể.
- Commit message: tiền tố `feat:`, `fix:`, `docs:`, `test:`, `chore:` kèm mã task nếu có (ví dụ `feat(pricing): price rules and PriceCalculator (T10)`).
- Nhánh mặc định là `master`. Không force push, không đổi tên nhánh, không đổi chế độ Public/Private của repo.

## 10. Tiết kiệm token
- Chỉ đọc file liên quan task hiện tại; không quét lại toàn repo mỗi phiên.
- Không đọc `node_modules/`, `backend/build/`, `.gradle/`, `frontend/dist/`, `.git/`, `package-lock.json` trừ khi thật sự cần gỡ lỗi.
- Giữ HANDOFF.md ngắn gọn, theo bullet.

## 11. Repo công khai
Tài khoản demo và mật khẩu dev mặc định chỉ dùng ở máy local, không dùng ở môi trường thật. Dữ liệu demo (seed) phải tách khỏi migration thường trước khi deploy. Không đưa dữ liệu cá nhân thật vào seed, test hay tài liệu. Không đưa liên kết riêng tư (bảng tính, tài liệu nội bộ) vào repo.

## 12. Tài liệu tham chiếu
| File | Mục đích |
|---|---|
| `AGENTS.md` | Quy tắc chung (file này) |
| `HANDOFF.md` | Trạng thái hiện tại, checkpoint, bước tiếp theo |
| `README.md` | Hướng dẫn chạy, tài khoản và URL demo |
| `docs/THIET_KE.md` | Kiến trúc, API, quy ước, việc cần xem lại khi deploy |
| `docs/DESIGN.md`, `docs/screens.md` | Design system và danh sách màn hình |
| `.env.example` | Danh sách biến môi trường (không chứa bí mật thật) |
