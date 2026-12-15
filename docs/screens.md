# Danh sách màn hình Stitch — Hệ thống Đặt Sân Bóng Mini

- **Stitch Project:** `Đặt sân bóng mini` (`projects/6256968950489956308`)
- **Design System Asset:** `Sân Cỏ Hiện Đại — Đặt Sân Bóng Mini` (`assets/112405754024226668`)
- **Tổng số màn hình hoàn chỉnh trên canvas:** 20 màn hình (9 màn hình Nhóm A · Khách đặt sân trên mobile `390px`; 11 màn hình Nhóm B · Chủ sân trên desktop `1440px` và mobile `390px`)

---

## Nhóm A: Khách đặt sân (Mobile-first `390px`)

| Mã | Stitch Screen ID | Tên màn hình trong Stitch | Thiết bị | Mô tả ngắn |
|---|---|---|---|---|
| **A1** | `6db56998b4e6462a9f995ce5d3acc947` | `Đặt Sân Bóng Mini Demo (/v/san-demo)` | Mobile `390px` | Trang đặt sân công khai gồm thông tin cụm sân, nút gọi, ô gợi ý AI, dải 7 ngày, chip sân/thời lượng, giờ trống kèm giá và bảng giá thu gọn. |
| **A1 (Rỗng)** | `5b3f097fcb4e4cb8b16098415c597efc` | `Đặt Sân Bóng Mini Demo - Trạng thái rỗng (/v/san-demo)` | Mobile `390px` | Trạng thái không còn khung giờ trống hoặc loại sân chưa có sân (ví dụ Sân 11) kèm gợi ý đổi ngày hoặc chuyển sang Sân 7. |
| **A2** | `3801b4ce7a654e2085088634b5e6a9d1` | `A2 - Kết quả gợi ý của AI (/v/san-demo)` | Mobile `390px` | Hiển thị 3 khung giờ AI gợi ý phù hợp nhất kèm giá, nhãn cao điểm, nút "Chọn giờ này" và tùy chọn quay lại form thường. |
| **A2 (Lỗi AI)** | `b5c39e04eca940c7a0c17c5b6b74030c` | `A2 - Kết quả gợi ý AI (Trạng thái lỗi AI) (/v/san-demo)` | Mobile `390px` | Trạng thái AI gặp lỗi hoặc chưa hiểu yêu cầu, hiển thị hộp báo lỗi thân thiện cùng nút chính "Dùng form thường" và nút thử lại. |
| **A3** | `72bfe95adc21497aaf2263e988b5d3aa` | `A3 - Form thông tin đặt sân (Bottom Sheet) (/v/san-demo)` | Mobile `390px` | Bottom sheet nhập Họ tên, Số điện thoại, Tên đội kèm thẻ tóm tắt sân/giờ/tổng tiền và nút "Xác nhận đặt sân". |
| **A4** | `4ddda088d59d4780996ff29f4c7eb8ea` | `A4 - Đặt sân thành công (/v/san-demo)` | Mobile `390px` | Trang xác nhận đặt sân thành công với tóm tắt lượt đặt, link tự hủy để sao chép, ghi chú chính sách hủy 24 giờ và nút chia sẻ/lưu. |
| **A5** | `dd5ba9868bbc4aec8abb826c697846bf` | `A5 - Trang xem và hủy lượt đặt qua link (kèm hộp xác nhận)` | Mobile `390px` | Trang xem chi tiết lượt đặt qua link riêng kèm nút "Hủy lượt đặt" và hộp thoại xác nhận trước khi hủy lịch. |
| **A5 (Hết hạn)** | `9f8a67d7b9174ebf950004e4b316be21` | `A5 - Trạng thái hết hạn hủy lượt đặt qua link (/v/san-demo)` | Mobile `390px` | Trạng thái quá thời hạn tự hủy trước 24 giờ: khóa nút hủy trực tuyến và hiển thị nút gọi trực tiếp chủ sân. |
| **A6** | `fb71632a817f43b49db26040d12a686f` | `A6 - Trạng thái lỗi 409: Khung giờ vừa có người đặt (/v/san-demo)` | Mobile `390px` | Hộp báo lỗi xung đột HTTP 409 "Khung giờ vừa có người đặt, vui lòng chọn giờ khác" kèm 2 khung giờ trống gần nhất. |

---

## Nhóm B: Chủ sân (Desktop `1440px` & Mobile `390px`)

| Mã | Stitch Screen ID | Tên màn hình trong Stitch | Thiết bị | Mô tả ngắn |
|---|---|---|---|---|
| **B1** | `4c4a5cbcdafd48d8b9d6479f20b153a8` | `B1 - Đăng nhập / Đăng ký chủ sân (Desktop 1440px)` | Desktop `1440px` | Card xác thực chủ sân ở giữa màn hình với 2 tab "Đăng nhập" / "Đăng ký" và thông báo lỗi xác thực inline. |
| **B2** | `63616bd0ec854d548ade98ed016f9bef` | `B2 - Lưới lịch theo ngày (Desktop 1440px)` | Desktop `1440px` | Màn hình chính của chủ sân: thanh chọn ngày, badge lượt đặt mới, lưới 06:00–24:00 bước 30 phút theo cột sân với đủ 5 màu trạng thái và ô trống bấm được. |
| **B2 (Mobile)** | `b56a5de1de934d7cb848281d4e11bd8c` | `B2 Mobile - Lưới lịch theo ngày cho chủ sân (Mobile 390px)` | Mobile `390px` | Bản di động của lưới lịch theo ngày với cột trục giờ cố định bên trái, cuộn ngang theo từng sân và toàn bộ nút chạm tối thiểu 44px. |
| **B3** | `62039c5c269c4b9ea70a68b0671b495c` | `B3 - Ngăn chi tiết lượt đặt (Drawer bên phải - Desktop 1440px)` | Desktop `1440px` | Drawer trượt bên phải hiển thị chi tiết khách, giờ, giá, nguồn đặt (Online/Điện thoại/AI) và 4 nút cập nhật trạng thái (Xác nhận, Đã đá, Bùng sân, Hủy). |
| **B4** | `19afe4b3333e47859decccfa83d2cd49` | `B4 - Modal tạo lịch thủ công (Desktop 1440px)` | Desktop `1440px` | Modal tạo lịch cho khách đặt ngoài với công tắc "Lặp lại hàng tuần", số tuần lặp và vùng cảnh báo chi tiết tuần bị trùng lịch. |
| **B5** | `78b0a94038e0471bb19353d61009363d` | `B5 - Khung điều hướng chung cho chủ sân (App Shell - Desktop 1440px)` | Desktop `1440px` | Khung bố cục chuẩn cho toàn bộ cổng chủ sân: sidebar 240px (Lịch, Sân, Giờ mở cửa, Bảng giá, Cài đặt) và topbar 64px (tên cụm sân, badge mới, Đăng xuất). |
| **B6** | `63af06a3fc844d0aad01b7bbebcc919c` | `B6 - Cài đặt cụm sân (Desktop 1440px)` | Desktop `1440px` | Trang cấu hình tên cụm sân, slug kèm xem trước `/v/san-demo`, địa chỉ, SĐT, chính sách hủy/đặt trước và hộp Link đặt sân kèm nút sao chép + mã QR. |
| **B7** | `91068dfee3b74dd283ca8baabe680388` | `B7 - Quản lý sân (Desktop 1440px)` | Desktop `1440px` | Bảng quản lý danh sách sân (tên, loại 5/7/11, công tắc bật/tắt trạng thái) kết hợp panel form thêm và chỉnh sửa thông tin sân. |
| **B8** | `aa92392c61cf453da5025dee9b62cb3a` | `B8 - Giờ mở cửa và bảo trì (Desktop 1440px)` | Desktop `1440px` | Bảng cấu hình giờ mở/đóng 7 ngày trong tuần kèm công tắc "Nghỉ cả ngày", bên dưới là danh sách và form thêm khoảng đóng sân bảo trì. |
| **B9** | `5731fa00db784abf82b124168b5656e7` | `B9 - Bảng giá sân (Desktop 1440px)` | Desktop `1440px` | Quản lý quy tắc giá theo loại sân, chip chọn thứ, khung giờ, giá/giờ, nhãn Thường/Cao điểm, banner cảnh báo quy tắc chồng giờ và hộp xem trước giá lượt 90 phút. |
| **B10** | `93820dd46c0e43299aa5c2e506332ef8` | `B10 - Trạng thái rỗng lần đầu: Chưa có sân nào (Desktop 1440px)` | Desktop `1440px` | Màn hình chào mừng lần đầu khi cụm sân chưa có sân nào, hướng dẫn 3 bước thiết lập: tạo sân, giờ mở cửa và bảng giá. |

---

## Ghi chú lịch sử chỉnh sửa trong Stitch

Khi đồng bộ khung điều hướng B5 ở Nhóm B bằng `edit_screens`, Stitch tạo phiên bản screen ID mới và giữ lại bản nháp cũ trong kho lưu trữ project. Các ID bản cũ đã được gỡ khỏi canvas chính (`update_project`) gồm:
- `15b35a8985184771b8a5c5029fda3360` (B2 cũ — thay bằng `63616bd0ec854d548ade98ed016f9bef`)
- `db1992989edb4a5daad9646efe4bc3d2` (B3 cũ — thay bằng `62039c5c269c4b9ea70a68b0671b495c`)
- `6eaff4d997d84381b7421c35ebe6eaa9` (B4 cũ — thay bằng `19afe4b3333e47859decccfa83d2cd49`)
- `779df9d43adb40558f3e1cf206bc91bc` (B6 cũ — thay bằng `63af06a3fc844d0aad01b7bbebcc919c`)
- `54446c26286e42d2bd3d826621a902d0` (B7 cũ — thay bằng `91068dfee3b74dd283ca8baabe680388`)
- `a1f930d69eef4ed99ef70675ae72668f` (B8 cũ — thay bằng `aa92392c61cf453da5025dee9b62cb3a`)
- `1bc829a036344354830ff000b79e36dc` (B10 cũ — thay bằng `93820dd46c0e43299aa5c2e506332ef8`)
