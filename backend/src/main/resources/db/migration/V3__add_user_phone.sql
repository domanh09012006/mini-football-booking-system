-- V3__add_user_phone.sql : bổ sung số điện thoại (nullable, không đặt UNIQUE) cho tài khoản chủ sân
ALTER TABLE users ADD COLUMN phone VARCHAR(20);
ALTER TABLE users ADD CONSTRAINT chk_users_phone CHECK (phone IS NULL OR phone ~ '^0[0-9]{9}$');
UPDATE users SET phone = '0900000000' WHERE email = 'demo@sanbong.vn' AND phone IS NULL;
