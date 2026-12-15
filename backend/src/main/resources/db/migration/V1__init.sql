-- V1__init.sql : schema nền tảng cho hệ thống đặt sân bóng mini
-- Quy ước: thời điểm lưu TIMESTAMPTZ (UTC), tiền lưu INT (VND), giờ trong ngày lưu TIME theo múi giờ của cụm sân.

CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE users (
  id            BIGSERIAL PRIMARY KEY,
  email         VARCHAR(255) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role          VARCHAR(20)  NOT NULL DEFAULT 'OWNER' CHECK (role IN ('OWNER', 'ADMIN')),
  created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Cụm sân (venue): một chủ sân có thể có nhiều cụm sân
CREATE TABLE venues (
  id                    BIGSERIAL PRIMARY KEY,
  owner_id              BIGINT       NOT NULL REFERENCES users(id),
  name                  VARCHAR(120) NOT NULL,
  slug                  VARCHAR(60)  NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
  address               VARCHAR(255),
  phone                 VARCHAR(20),
  timezone              VARCHAR(50)  NOT NULL DEFAULT 'Asia/Ho_Chi_Minh',
  slot_step_min         INT NOT NULL DEFAULT 30  CHECK (slot_step_min IN (15, 30, 60)),
  min_notice_min        INT NOT NULL DEFAULT 60  CHECK (min_notice_min >= 0),
  max_advance_days      INT NOT NULL DEFAULT 30  CHECK (max_advance_days BETWEEN 1 AND 180),
  cancel_before_hours   INT NOT NULL DEFAULT 24  CHECK (cancel_before_hours >= 0),
  max_pending_per_phone INT NOT NULL DEFAULT 3   CHECK (max_pending_per_phone >= 1),
  created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_venues_owner ON venues(owner_id);

CREATE TABLE pitches (
  id        BIGSERIAL PRIMARY KEY,
  venue_id  BIGINT      NOT NULL REFERENCES venues(id) ON DELETE CASCADE,
  name      VARCHAR(80) NOT NULL,
  type      VARCHAR(10) NOT NULL CHECK (type IN ('FIVE', 'SEVEN', 'ELEVEN')),
  active    BOOLEAN     NOT NULL DEFAULT TRUE,
  UNIQUE (venue_id, name)
);

-- Giờ mở cửa theo thứ (1 = Thứ Hai ... 7 = Chủ nhật); close_time có thể là 24:00
CREATE TABLE opening_hours (
  id         BIGSERIAL PRIMARY KEY,
  venue_id   BIGINT   NOT NULL REFERENCES venues(id) ON DELETE CASCADE,
  weekday    SMALLINT NOT NULL CHECK (weekday BETWEEN 1 AND 7),
  open_time  TIME     NOT NULL,
  close_time TIME     NOT NULL,
  CHECK (close_time > open_time),
  UNIQUE (venue_id, weekday)
);

-- Bảng giá: giá theo giờ, áp dụng cho loại sân + các thứ + khung giờ
-- Quy ước: các rule của cùng venue và loại sân không được chồng nhau (service kiểm tra khi lưu)
CREATE TABLE price_rules (
  id            BIGSERIAL PRIMARY KEY,
  venue_id      BIGINT     NOT NULL REFERENCES venues(id) ON DELETE CASCADE,
  pitch_type    VARCHAR(10) NOT NULL CHECK (pitch_type IN ('FIVE', 'SEVEN', 'ELEVEN')),
  weekdays      SMALLINT[] NOT NULL CHECK (cardinality(weekdays) > 0),
  start_time    TIME NOT NULL,
  end_time      TIME NOT NULL,
  price_per_hour INT NOT NULL CHECK (price_per_hour >= 0),
  label         VARCHAR(40),
  CHECK (end_time > start_time)
);
CREATE INDEX idx_price_rules_venue ON price_rules(venue_id, pitch_type);

-- Khoảng đóng sân (bảo trì, giải đấu, nghỉ lễ)
CREATE TABLE closures (
  id       BIGSERIAL PRIMARY KEY,
  pitch_id BIGINT      NOT NULL REFERENCES pitches(id) ON DELETE CASCADE,
  start_at TIMESTAMPTZ NOT NULL,
  end_at   TIMESTAMPTZ NOT NULL,
  reason   VARCHAR(200),
  CHECK (end_at > start_at)
);
CREATE INDEX idx_closures_pitch_time ON closures(pitch_id, start_at);

-- Chuỗi lịch cố định hàng tuần: mỗi buổi là một booking riêng cùng series_id
CREATE TABLE booking_series (
  id         BIGSERIAL PRIMARY KEY,
  venue_id   BIGINT      NOT NULL REFERENCES venues(id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE bookings (
  id             BIGSERIAL PRIMARY KEY,
  venue_id       BIGINT       NOT NULL REFERENCES venues(id),
  pitch_id       BIGINT       NOT NULL REFERENCES pitches(id),
  series_id      BIGINT       REFERENCES booking_series(id),
  customer_name  VARCHAR(100) NOT NULL,
  phone          VARCHAR(20)  NOT NULL,
  team_name      VARCHAR(80),
  start_at       TIMESTAMPTZ  NOT NULL,
  end_at         TIMESTAMPTZ  NOT NULL,
  price          INT          NOT NULL CHECK (price >= 0),
  status         VARCHAR(20)  NOT NULL DEFAULT 'CONFIRMED'
                 CHECK (status IN ('CONFIRMED', 'CANCELLED', 'COMPLETED', 'NO_SHOW')),
  source         VARCHAR(20)  NOT NULL DEFAULT 'ONLINE'
                 CHECK (source IN ('ONLINE', 'PHONE', 'AI')),
  cancel_token   VARCHAR(64)  NOT NULL UNIQUE,
  seen_by_owner  BOOLEAN      NOT NULL DEFAULT FALSE,
  created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
  CHECK (end_at > start_at),
  -- Chặn trùng giờ trên cùng một sân ngay ở database, kể cả khi hai request đến cùng lúc
  CONSTRAINT no_overlapping_bookings
    EXCLUDE USING gist (
      pitch_id WITH =,
      tstzrange(start_at, end_at) WITH &&
    ) WHERE (status <> 'CANCELLED')
);
CREATE INDEX idx_bookings_venue_start ON bookings(venue_id, start_at);
CREATE INDEX idx_bookings_phone       ON bookings(phone, status);
CREATE INDEX idx_bookings_series      ON bookings(series_id);
