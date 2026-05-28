-- Ensure a system user exists for watch progress / requests tracking.
-- If users were already created via onboarding, this is a no-op.
INSERT INTO users (username, password_hash, role, preferred_ui_language)
SELECT 'system', 'no-login', 'ADMIN', 'en'
WHERE NOT EXISTS (SELECT 1 FROM users LIMIT 1);
