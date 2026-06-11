-- V2: Add unique indexes and GIN index on users JSONB columns
CREATE UNIQUE INDEX IF NOT EXISTS idx_users_username ON user_service.users (username);
CREATE UNIQUE INDEX IF NOT EXISTS idx_users_email    ON user_service.users (email);

CREATE INDEX IF NOT EXISTS idx_users_roles ON user_service.users USING GIN (roles jsonb_path_ops);
