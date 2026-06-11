-- V6: Seed initial admin user for first-time setup
-- Credentials: admin@monoflexia.com / Admin@Flex1!
-- IMPORTANT: Change the password immediately after first login in production.
-- This user is only inserted if no users exist (idempotent).

INSERT INTO user_service.users (id, username, email, password_hash, roles, properties, created_at)
SELECT
    gen_random_uuid(),
    'admin',
    'admin@monoflexia.com',
    '$2a$10$IE4qsUxCdm7HTY2HU0s2z.wtyIYrVLpyqfffgjF09jf/EVRxw.xqS',
    '["USER","ADMIN"]'::jsonb,
    '{}'::jsonb,
    NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM user_service.users
);
