# Design System — Đặt Sân Bóng Mini (`Sân Cỏ Hiện Đại`)

- **Stitch Project:** `Đặt sân bóng mini` (`projects/6256968950489956308`)
- **Stitch Design System Asset:** `Sân Cỏ Hiện Đại — Đặt Sân Bóng Mini` (`assets/112405754024226668`)
- **Ngôn ngữ & Định dạng:** 100% tiếng Việt có dấu đầy đủ
  - Số điện thoại: `0901 234 567` (trên lưới lịch chủ sân rút gọn dạng `0901 234 ***`)
  - Tiền tệ: `300.000đ`, `750.000đ`, `1.200.000đ` (dùng `tabular-nums`)
  - Giờ 24 giờ: `06:00` đến `24:00`, khung giờ dạng `18:00 - 19:30`
  - Ngày: `Thứ Ba, 05/01` hoặc `Thứ Ba, 05/01/2026`

---

## 1. Bảng màu (Color Palette)

### 1.1. Bảng màu chuẩn thiết kế (Semantic Tokens)

| Vai trò | Tên token | Mã Hex | Mục đích sử dụng |
|---|---|---|---|
| **Primary (Chủ đạo)** | `grass-700` | `#15803D` | Nút CTA chính, chip/tab đang chọn, link xem trước, toggle bật, viền nhấn |
| **Primary Hover / Đậm** | `grass-800` | `#166534` | Trạng thái hover/active của nút chính, chữ trên nền xanh nhạt |
| **Primary Sáng** | `grass-600` | `#16A34A` | Viền trái khối lịch đã xác nhận, icon thành công |
| **Primary Nhạt** | `grass-100` | `#DCFCE7` | Nền badge "Đã xác nhận", mục sidebar đang active, nút gọi điện thoại |
| **Primary Tint** | `grass-50` | `#F0FDF4` | Nền thẻ tóm tắt đặt sân, thẻ bước đang cần làm |
| **Primary Border Nhạt** | `grass-200` | `#BBF7D0` | Viền thẻ tóm tắt đặt sân, nút phụ xanh |
| **Accent Giờ cao điểm** | `amber-600` | `#D97706` | Màu nhấn chính cho khung giờ cao điểm (17:00 - 22:00) |
| **Accent Sáng / Chấm mới** | `amber-500` | `#F59E0B` | Chấm tròn 8px báo lượt đặt mới chưa xem, viền badge cao điểm/cảnh báo |
| **Accent Nền nhạt** | `amber-100` | `#FEF3C7` | Nền badge "Cao điểm", banner chính sách hủy, cảnh báo chồng bảng giá |
| **Accent Chữ đậm** | `amber-800` | `#92400E` | Chữ trên nền hổ phách nhạt (đạt chuẩn tương phản đọc ngoài trời) |
| **Nền tổng thể** | `slate-50` | `#F8FAFC` | Nền trang toàn cục (mobile & desktop) |
| **Bề mặt Card / Modal** | `white` | `#FFFFFF` | Card nội dung, Sidebar, Topbar, Modal, Drawer, Bottom Sheet |
| **Bề mặt phụ** | `slate-100` | `#F1F5F9` | Nền ô link hủy, nút phụ hủy thao tác, trạng thái đã hủy |
| **Viền mặc định** | `slate-200` | `#E2E8F0` | Viền card, viền bảng, đường phân cách, ô giờ trống |
| **Viền nhấn nhẹ / Input** | `slate-300` | `#CBD5E1` | Viền input, nút phụ, viền khối đã hủy |
| **Chữ chính** | `slate-900` | `#0F172A` | Tiêu đề, giờ thi đấu, tên sân, tên đội, nội dung chính |
| **Chữ phụ** | `slate-600` / `slate-700` | `#475569` / `#334155` | Địa chỉ, phụ đề, nhãn trường form |
| **Chữ mờ / Ghi chú** | `slate-500` | `#64748B` | Placeholder, thời gian phụ, mô tả phụ |
| **Lỗi / Nguy hiểm** | `red-600` | `#DC2626` | Nút Bùng sân / Hủy lượt đặt, icon lỗi 409, viền/chữ cảnh báo trùng lịch |
| **Lỗi nền nhạt** | `red-50` / `red-100` | `#FEF2F2` / `#FEE2E2` | Hộp lỗi AI, cảnh báo trùng lịch tuần, nền trạng thái Bùng sân |
| **Lỗi chữ đậm** | `red-800` | `#991B1B` | Chữ trên nền đỏ nhạt (`#FEE2E2`) |
| **Backdrop Overlay** | `slate-900/45` | `rgba(15, 23, 42, 0.45)` | Lớp phủ mờ phía sau Bottom Sheet, Modal và Drawer |

### 1.2. Ánh xạ Material 3 Tokens trong Stitch (`assets/112405754024226668`)

Khi sinh giao diện bằng Stitch (`colorVariant: FIDELITY`, `customColor: #15803D`), Stitch tạo bộ `namedColors` phục vụ preview trực tiếp trên canvas:
- `primary`: `#00652c` · `primary-container`: `#15803d` · `primary-fixed`: `#95f8a7` · `on-primary-fixed-variant`: `#005323`
- `tertiary`: `#854600` · `tertiary-container`: `#a95b00` · `tertiary-fixed`: `#ffdcc3` · `on-tertiary-fixed-variant`: `#6e3900`
- `secondary`: `#515f74` · `secondary-container`: `#d5e3fd` · `on-secondary-fixed-variant`: `#3a485c`
- `error`: `#ba1a1a` · `error-container`: `#ffdad6` · `on-error-container`: `#93000a`
- `background` / `surface`: `#faf8ff` *(khi code frontend thực tế ưu tiên dùng `#F8FAFC` làm nền trung tính)* · `surface-container-lowest`: `#ffffff` · `on-surface`: `#131b2e`

---

## 2. Màu trạng thái lượt đặt (Booking Status Colors)

Áp dụng đồng nhất trên lưới lịch chủ sân (B2, B2-Mobile), ngăn chi tiết (B3) và trang xem lượt đặt của khách (A5):

| Trạng thái | Nền | Viền (trái 4px / border) | Chữ | Quy tắc hiển thị thêm |
|---|---|---|---|---|
| **Đã xác nhận** | `#DCFCE7` | `#16A34A` | `#166534` | Trạng thái mặc định khi khách hoặc chủ sân đặt thành công |
| **Đã đá** | `#E2E8F0` | `#64748B` | `#334155` | Tông xanh xám trung tính phân biệt với lịch sắp đá |
| **Bùng sân** | `#FEE2E2` | `#DC2626` | `#991B1B` | Nhấn mạnh cảnh báo đỏ để chủ sân dễ theo dõi |
| **Đã hủy** | `#F1F5F9` | `#CBD5E1` | `#64748B` | Tên đội và khung giờ **gạch ngang (`line-through`)** |
| **Lượt đặt mới chưa xem** | Badge `#FEF3C7` | Viền `#F59E0B` | `#92400E` | **Chấm tròn hổ phách `#F59E0B` (8px)** ở góc trên bên phải khối lịch + badge đếm trên Topbar |

**Badge nguồn đặt (Screen B3):**
- `Online`: nền `#EFF6FF`, viền `#BFDBFE`, chữ `#1D4ED8`
- `Điện thoại`: nền `#F0FDF4`, viền `#BBF7D0`, chữ `#15803D`
- `AI`: nền `#FEF3C7`, viền `#FDE68A`, chữ `#92400E`

---

## 3. Typography (Font & Cỡ chữ)

- **Font chính:** `Be Vietnam Pro` (Google Fonts, trọng số `400`, `500`, `600`, `700`, `800`) cho toàn bộ `headline`, `body` và `label`.
- **Số liệu thời gian & giá tiền:** Luôn bật `font-variant-numeric: tabular-nums` (`tabular-nums`) để các cột giờ (`06:00` – `24:00`) và giá (`300.000đ`) thẳng hàng.

| Cấp chữ | Token | Size | Weight | Line Height | Letter Spacing | Dùng cho |
|---|---|---|---|---|---|---|
| Display Large | `display-lg` | `28px` | `700` | `36px` | `-0.02em` | Tiêu đề chào mừng / số tiền lớn nổi bật |
| Headline XL | `headline-xl` | `24px` | `700` | `32px` | `-0.015em` | Tiêu đề trang Desktop (B2, B6–B10) |
| Headline LG | `headline-lg` | `20px` | `700` | `28px` | `-0.01em` | Tên cụm sân trên Mobile (A1), tổng tiền thanh toán (A3, B3) |
| Headline MD | `headline-md` | `18px` | `600` | `26px` | `-0.005em` | Tiêu đề Modal / Drawer / Bottom Sheet |
| Body LG | `body-lg` | `16px` | `400` | `24px` | `0px` | Tên sân, nội dung mô tả chính trên desktop |
| Body MD | `body-md` | `14px` | `400` | `20px` | `0px` | Nội dung chính, ô nhập liệu, bảng dữ liệu |
| Body SM | `body-sm` | `12px` | `400` | `18px` | `0px` | Địa chỉ, chú thích phụ, SĐT rút gọn trên khối lịch |
| Label LG | `label-lg` | `15px` | `600` | `20px` | `0px` | Nhãn nút hành động chính trên mobile |
| Label MD | `label-md` | `13px` | `600` | `18px` | `0.01em` | Nhãn chip ngày, chip sân, tiêu đề bảng |
| Label SM | `label-sm` | `11px` | `600` | `16px` | `0.02em` | Badge trạng thái, badge "Cao điểm", giờ trục dọc |

---

## 4. Bo góc, Bóng đổ & Khoảng cách

### 4.1. Bo góc (Border Radius)
- **Nút bấm, ô input, dropdown, nút giờ trống:** `8px` (`rounded-lg`)
- **Card, Drawer, Panel bảng, Hộp tóm tắt/cảnh báo:** `12px` (`rounded-xl`)
- **Modal, Bottom Sheet (bo 2 góc trên), Card Auth/Onboarding:** `16px` (`rounded-2xl`)
- **Chip chọn ngày/loại sân/thời lượng, Badge trạng thái:** `9999px` (`rounded-full`)

### 4.2. Bóng đổ (Elevation)
- **Card mặc định:** `0 1px 3px rgba(15, 23, 42, 0.08)` (`shadow-sm`) + viền `1px solid #E2E8F0`
- **Modal / Bottom Sheet / Drawer:** `0 10px 25px rgba(15, 23, 42, 0.12)` (`shadow-xl`)

### 4.3. Hệ thống khoảng cách & Khung hiển thị (Spacing & Layout)
- **Thang khoảng cách:** `space-xs = 4px`, `space-sm = 8px`, `space-md = 16px`, `space-lg = 24px`, `space-xl = 32px`
- **Mobile-first (Khách & B2 Mobile):** Khung chuẩn `390px` (`max-w-[390px]`), padding ngang `16px`, khoảng cách giữa các section `16px–20px`.
- **Desktop Chủ sân (B1–B10):** Khung `1440px`:
  - **Sidebar trái cố định:** rộng `240px` (`w-60`), nền `#FFFFFF`, viền phải `1px #E2E8F0`
  - **Topbar:** cao `64px` (`h-16`), nền `#FFFFFF`, viền dưới `1px #E2E8F0`
  - **Vùng nội dung chính:** padding `24px`, gap giữa các cột/khối `24px`

---

## 5. Quy tắc Component

1. **Nút bấm & Vùng chạm trên Mobile (`>= 44px`):**
   - Toàn bộ nút bấm, nút icon trên header (`44x44px` / `w-11 h-11`), chip ngày/sân/thời lượng (`min-h-[44px]`), nút giờ trống (`min-h-[48px]`) và CTA chính (`44px–48px`) phải đạt chiều cao tối thiểu `44px` để dùng bằng một tay ngoài trời.
2. **Chip lọc & Thanh chọn 7 ngày:**
   - Trạng thái chưa chọn: nền `#FFFFFF`, viền `1px #E2E8F0`, chữ `#0F172A`.
   - Trạng thái đang chọn: nền `#15803D`, chữ `#FFFFFF`, in đậm `600`.
3. **Nút giờ trống kèm giá (A1):**
   - Hiển thị giờ 24h (`18:00 - 19:30`) + giá (`750.000đ`) trên 2 dòng rõ ràng; nếu thuộc giờ cao điểm gắn thêm badge `"Cao điểm"` (`#FEF3C7` / `#92400E`).
4. **Khung điều hướng chủ sân (B5):**
   - Sidebar gồm đúng 5 mục: `Lịch`, `Sân`, `Giờ mở cửa`, `Bảng giá`, `Cài đặt` + chân sidebar `Đang đăng nhập: demo@sanbong.vn`.
   - Topbar hiển thị tên cụm sân (`Sân Bóng Mini Demo`), pill slug (`/v/san-demo`), badge số lượt đặt mới chấm `#F59E0B` và nút `Đăng xuất`.
   - Trên mobile (`390px`), sidebar tự động thu thành Drawer qua nút menu `44x44px`.
5. **Lưới lịch theo ngày (B2 & B2-Mobile):**
   - Trục giờ dọc từ `06:00` đến `24:00` bước `30 phút` (36 khe giờ, mỗi khe `36px` trên desktop / `48px` trên mobile); dải `17:00 - 22:00` đánh dấu nhẹ giờ cao điểm.
   - Ô trống hiển thị tương tác bấm thêm lịch (`+ Đặt lịch` khi hover trên desktop, icon `+` trên mobile).
   - Trên mobile cuộn ngang theo cột sân (`overflow-x-auto`), giữ cố định cột trục giờ bên trái.
6. **Bottom Sheet, Modal & Drawer:**
   - Bottom Sheet (A3): bo 2 góc trên `16px`, có drag handle, nút đóng `44x44px`, CTA dính đáy.
   - Drawer (B3): rộng `440px` trượt từ cạnh phải, phần cập nhật trạng thái (`Xác nhận`, `Đã đá`, `Bùng sân`, `Hủy lượt đặt`) cố định ở đáy.
   - Modal (B4, A5, A6): bo `16px`, hiển thị rõ cảnh báo xung đột/trùng tuần trước khi xác nhận.
