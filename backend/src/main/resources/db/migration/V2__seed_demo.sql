-- V2__seed_demo.sql : dữ liệu demo khởi đầu (tài khoản chủ sân, cụm sân san-demo, bảng giá, booking hôm nay và ngày mai)
-- Tài khoản demo:
--   Email: demo@sanbong.vn
--   Mật khẩu plaintext: demo1234

INSERT INTO users (email, password_hash, role)
VALUES (
  'demo@sanbong.vn',
  '$2a$10$v7/eRGUCRA7Btf3BDRjMAOZqQHbWjuet9YEGVke1rt91T4IO4h4x2',
  'OWNER'
);

INSERT INTO venues (
  owner_id,
  name,
  slug,
  address,
  phone,
  timezone,
  slot_step_min,
  min_notice_min,
  max_advance_days,
  cancel_before_hours,
  max_pending_per_phone
)
VALUES (
  (SELECT id FROM users WHERE email = 'demo@sanbong.vn'),
  'Sân Bóng Mini Demo',
  'san-demo',
  '123 Nguyễn Trãi, Thanh Xuân, Hà Nội',
  '0901234567',
  'Asia/Ho_Chi_Minh',
  30,
  60,
  30,
  24,
  3
);

-- 3 sân: 2 sân 5 người, 1 sân 7 người
INSERT INTO pitches (venue_id, name, type, active)
VALUES
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'Sân 5A', 'FIVE', TRUE),
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'Sân 5B', 'FIVE', TRUE),
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'Sân 7A', 'SEVEN', TRUE);

-- Giờ mở cửa 06:00 - 24:00 tất cả các ngày trong tuần (1 = Thứ Hai ... 7 = Chủ nhật)
INSERT INTO opening_hours (venue_id, weekday, open_time, close_time)
SELECT
  (SELECT id FROM venues WHERE slug = 'san-demo'),
  d.weekday,
  TIME '06:00:00',
  TIME '24:00:00'
FROM generate_series(1, 7) AS d(weekday);

-- Bảng giá: giờ thường, giờ cao điểm (17:00-22:00), giờ muộn (22:00-24:00); cuối tuần cao hơn ngày thường
INSERT INTO price_rules (venue_id, pitch_type, weekdays, start_time, end_time, price_per_hour, label)
VALUES
  -- Sân 5: Thứ 2 - Thứ 6
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'FIVE', ARRAY[1,2,3,4,5]::smallint[], TIME '06:00:00', TIME '17:00:00', 300000, 'Giờ thường (T2–T6)'),
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'FIVE', ARRAY[1,2,3,4,5]::smallint[], TIME '17:00:00', TIME '22:00:00', 500000, 'Giờ cao điểm (T2–T6)'),
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'FIVE', ARRAY[1,2,3,4,5]::smallint[], TIME '22:00:00', TIME '24:00:00', 350000, 'Giờ muộn (T2–T6)'),
  -- Sân 5: Thứ 7 - Chủ nhật
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'FIVE', ARRAY[6,7]::smallint[], TIME '06:00:00', TIME '17:00:00', 380000, 'Giờ thường cuối tuần'),
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'FIVE', ARRAY[6,7]::smallint[], TIME '17:00:00', TIME '22:00:00', 600000, 'Cao điểm cuối tuần'),
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'FIVE', ARRAY[6,7]::smallint[], TIME '22:00:00', TIME '24:00:00', 420000, 'Giờ muộn cuối tuần'),
  -- Sân 7: Thứ 2 - Thứ 6
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'SEVEN', ARRAY[1,2,3,4,5]::smallint[], TIME '06:00:00', TIME '17:00:00', 500000, 'Sân 7 thường (T2–T6)'),
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'SEVEN', ARRAY[1,2,3,4,5]::smallint[], TIME '17:00:00', TIME '22:00:00', 800000, 'Sân 7 cao điểm (T2–T6)'),
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'SEVEN', ARRAY[1,2,3,4,5]::smallint[], TIME '22:00:00', TIME '24:00:00', 550000, 'Sân 7 muộn (T2–T6)'),
  -- Sân 7: Thứ 7 - Chủ nhật
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'SEVEN', ARRAY[6,7]::smallint[], TIME '06:00:00', TIME '17:00:00', 600000, 'Sân 7 thường cuối tuần'),
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'SEVEN', ARRAY[6,7]::smallint[], TIME '17:00:00', TIME '22:00:00', 950000, 'Sân 7 cao điểm cuối tuần'),
  ((SELECT id FROM venues WHERE slug = 'san-demo'), 'SEVEN', ARRAY[6,7]::smallint[], TIME '22:00:00', TIME '24:00:00', 650000, 'Sân 7 muộn cuối tuần');

-- Booking mẫu cho hôm nay và ngày mai theo múi giờ Asia/Ho_Chi_Minh
INSERT INTO bookings (
  venue_id,
  pitch_id,
  customer_name,
  phone,
  team_name,
  start_at,
  end_at,
  price,
  status,
  source,
  cancel_token,
  seen_by_owner
)
VALUES
  (
    (SELECT id FROM venues WHERE slug = 'san-demo'),
    (SELECT p.id FROM pitches p JOIN venues v ON p.venue_id = v.id WHERE v.slug = 'san-demo' AND p.name = 'Sân 5A'),
    'Nguyễn Văn An',
    '0912345678',
    'FC Thanh Xuân',
    (((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + TIME '08:00:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    (((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + TIME '09:30:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    450000,
    'COMPLETED',
    'PHONE',
    'demo-token-today-1',
    TRUE
  ),
  (
    (SELECT id FROM venues WHERE slug = 'san-demo'),
    (SELECT p.id FROM pitches p JOIN venues v ON p.venue_id = v.id WHERE v.slug = 'san-demo' AND p.name = 'Sân 5A'),
    'Trần Minh Tuấn',
    '0987654321',
    'FC Bách Khoa',
    (((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + TIME '18:00:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    (((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + TIME '19:30:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    750000,
    'CONFIRMED',
    'ONLINE',
    'demo-token-today-2',
    FALSE
  ),
  (
    (SELECT id FROM venues WHERE slug = 'san-demo'),
    (SELECT p.id FROM pitches p JOIN venues v ON p.venue_id = v.id WHERE v.slug = 'san-demo' AND p.name = 'Sân 5B'),
    'Lê Hoàng Nam',
    '0909888777',
    'Đội Gió Đông',
    (((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + TIME '19:00:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    (((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + TIME '20:00:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    500000,
    'CONFIRMED',
    'ONLINE',
    'demo-token-today-3',
    TRUE
  ),
  (
    (SELECT id FROM venues WHERE slug = 'san-demo'),
    (SELECT p.id FROM pitches p JOIN venues v ON p.venue_id = v.id WHERE v.slug = 'san-demo' AND p.name = 'Sân 7A'),
    'Phạm Quốc Bảo',
    '0933444555',
    'FC Hà Thành',
    (((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + TIME '17:30:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    (((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + TIME '19:00:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    1200000,
    'CONFIRMED',
    'PHONE',
    'demo-token-today-4',
    TRUE
  ),
  (
    (SELECT id FROM venues WHERE slug = 'san-demo'),
    (SELECT p.id FROM pitches p JOIN venues v ON p.venue_id = v.id WHERE v.slug = 'san-demo' AND p.name = 'Sân 5B'),
    'Vũ Đức Huy',
    '0944555666',
    'FC Sông Hồng',
    (((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + TIME '17:00:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    (((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + TIME '18:00:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    500000,
    'CANCELLED',
    'ONLINE',
    'demo-token-today-5',
    TRUE
  ),
  (
    (SELECT id FROM venues WHERE slug = 'san-demo'),
    (SELECT p.id FROM pitches p JOIN venues v ON p.venue_id = v.id WHERE v.slug = 'san-demo' AND p.name = 'Sân 5A'),
    'Đặng Quang Hải',
    '0966777888',
    'FC Ngôi Sao',
    ((((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + 1) + TIME '17:30:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    ((((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + 1) + TIME '19:00:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    750000,
    'CONFIRMED',
    'ONLINE',
    'demo-token-tomorrow-1',
    FALSE
  ),
  (
    (SELECT id FROM venues WHERE slug = 'san-demo'),
    (SELECT p.id FROM pitches p JOIN venues v ON p.venue_id = v.id WHERE v.slug = 'san-demo' AND p.name = 'Sân 7A'),
    'Hoàng Anh Tú',
    '0977888999',
    'FC Trẻ Hà Nội',
    ((((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + 1) + TIME '19:30:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    ((((CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + 1) + TIME '21:00:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'),
    1200000,
    'CONFIRMED',
    'PHONE',
    'demo-token-tomorrow-2',
    TRUE
  );
