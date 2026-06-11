-- V5: Change default user role from ["USER","ADMIN"] to ["USER"] (C2).
--
-- Context: The original default granted every registered user the ADMIN role, making
-- role-based access control ineffective. From this migration onward, newly created
-- users receive only the USER role. ADMIN must be granted explicitly.
--
-- Existing rows that carry only the old default value are reset to ["USER"].
-- Rows with a custom role set (i.e., someone deliberately changed them) are left untouched.

ALTER TABLE user_service.users
    ALTER COLUMN roles SET DEFAULT '["USER"]';

UPDATE user_service.users
SET    roles = '["USER"]'::jsonb
WHERE  roles = '["USER","ADMIN"]'::jsonb;
