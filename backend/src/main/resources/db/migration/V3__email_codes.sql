-- Email verification and password reset codes. Accounts that existed before this change count as verified.
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS email_verified boolean NOT NULL DEFAULT true;
CREATE INDEX IF NOT EXISTS idx_app_users_unverified ON app_users(created_at) WHERE NOT email_verified;

-- One active code per account and purpose. Only a BCrypt hash of the code is stored.
CREATE TABLE IF NOT EXISTS email_codes(
  id uuid PRIMARY KEY,
  user_id uuid NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
  purpose varchar(20) NOT NULL,
  code_hash varchar(100) NOT NULL,
  sent_at timestamptz NOT NULL,
  expires_at timestamptz NOT NULL,
  attempts integer NOT NULL DEFAULT 0,
  window_started_at timestamptz NOT NULL,
  sends_in_window integer NOT NULL DEFAULT 1,
  CONSTRAINT uq_email_codes_user_purpose UNIQUE (user_id, purpose)
);
