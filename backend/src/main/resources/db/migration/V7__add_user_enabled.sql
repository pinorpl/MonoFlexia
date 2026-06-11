-- Add enabled flag for email-verification flow.
-- Existing users (including the seeded admin) are activated immediately.
ALTER TABLE user_service.users
    ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT false;

UPDATE user_service.users SET enabled = true;
