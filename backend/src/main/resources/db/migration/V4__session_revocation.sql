-- Sessions can be ended before their token expires. Every token carries the account's session version;
-- raising it (password change or reset, "sign out everywhere") ends every session issued before.
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS session_version integer NOT NULL DEFAULT 0;

-- Tokens ended one at a time by signing out. Rows are only needed until the token would have expired anyway.
CREATE TABLE IF NOT EXISTS revoked_tokens(
  token_id uuid PRIMARY KEY,
  expires_at timestamptz NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_revoked_tokens_expiry ON revoked_tokens(expires_at);
