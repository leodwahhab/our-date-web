-- Email + password sign-in, handled by the API (no Supabase Auth). One row per user; it goes
-- with the user's app_user row on account deletion.
CREATE TABLE user_credential (
    user_id       uuid PRIMARY KEY REFERENCES app_user (id) ON DELETE CASCADE,
    -- Stored trimmed and lower-cased by the API, so the unique constraint is case-insensitive.
    email         varchar(254) NOT NULL UNIQUE,
    -- Spring Security's delegating format, e.g. "{bcrypt}$2a$10$...". Never the password itself.
    password_hash varchar(255) NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now()
);

-- See V1__create_app_user.sql.
ALTER TABLE user_credential ENABLE ROW LEVEL SECURITY;
