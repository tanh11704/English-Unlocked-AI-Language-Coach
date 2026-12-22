-- EUALC-24: xác thực email + phiên (DATABASE DESIGN §2.1a, §4)

alter table identity.app_user add column password_hash text;   -- Argon2id; null với tài khoản chỉ OAuth

create table identity.pending_registration (
  id uuid primary key,                         -- registrationId (UUIDv7) trả cho client
  email citext not null,
  display_name text not null,
  password_hash text,                          -- Argon2id của đúng lần đăng ký này; null khi decoy
  code_hash text not null,                     -- HMAC-SHA256(khóa riêng, registrationId + mã 6 số)
  failed_attempts smallint not null default 0 check (failed_attempts between 0 and 5),
  is_decoy boolean not null default false,     -- email đã có tài khoản: chạy như thật, không bao giờ xác thực
  expires_at timestamptz not null,             -- mã hiện tại: phát hành + 15 phút; resend đặt lại
  consumed_at timestamptz,                     -- đã xác thực
  invalidated_at timestamptz,                  -- lần đăng ký bị hủy hẳn
  created_at timestamptz not null default now(),
  check (is_decoy or password_hash is not null)
);
create index idx_pending_registration_open on identity.pending_registration (email, created_at desc)
  where consumed_at is null and invalidated_at is null and not is_decoy;

create table identity.email_send_log (         -- giới hạn thư theo email: 1/60 giây, 5/giờ, 10/ngày
  id uuid primary key,
  email citext not null,
  kind text not null check (kind in ('VERIFICATION_CODE', 'ALREADY_REGISTERED')),
  sent_at timestamptz not null
);
create index idx_email_send_log_email on identity.email_send_log (email, sent_at desc);

create table identity.external_identity (
  id uuid primary key,
  user_id uuid not null references identity.app_user(id),
  provider text not null check (provider in ('GOOGLE', 'APPLE')),
  subject text not null,                       -- claim sub của provider
  email citext,                                -- email lúc liên kết (Apple có thể là relay)
  created_at timestamptz not null default now(),
  unique (provider, subject)
);

create table identity.refresh_token (
  id uuid primary key,
  user_id uuid not null references identity.app_user(id),
  family_id uuid not null,                     -- một thiết bị; claim sid của access token
  token_hash char(64) unique not null,         -- SHA-256 hex của token ngẫu nhiên 256 bit
  issued_at timestamptz not null,
  expires_at timestamptz not null,             -- trượt: issued_at + 30 ngày mỗi lần xoay
  rotated_at timestamptz,                      -- đã đổi lấy token kế tiếp (ân hạn 60 giây)
  replaced_by uuid references identity.refresh_token(id),
  revoked_at timestamptz,
  revoke_reason text check (revoke_reason in ('LOGOUT', 'LOGOUT_ALL', 'REUSE', 'GRACE_REPLACED', 'ACCOUNT_LINKED'))
);
create index idx_refresh_token_family on identity.refresh_token (family_id);
create index idx_refresh_token_user_active on identity.refresh_token (user_id) where revoked_at is null;
