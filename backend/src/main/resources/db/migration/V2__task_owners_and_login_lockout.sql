-- Who created each task (only they or an admin may edit or delete it). Existing tasks have no owner.
ALTER TABLE tasks ADD COLUMN IF NOT EXISTS owner_id uuid REFERENCES app_users(id) ON DELETE SET NULL;
CREATE INDEX IF NOT EXISTS idx_tasks_owner ON tasks(owner_id);

-- Temporary account lockout after repeated failed sign-ins.
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS failed_logins integer NOT NULL DEFAULT 0;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS locked_until timestamptz;
