-- Flyway callback: runs after every migrate, outside the migration transactions.
-- Flyway's history table lives in "public" too; hide it from the Supabase Data API (see
-- V1__create_app_user.sql). Idempotent.
ALTER TABLE flyway_schema_history ENABLE ROW LEVEL SECURITY;
