-- One row per person, keyed by the Supabase auth.users id (JWT sub). No foreign key to
-- auth.users: that schema belongs to Supabase and does not exist in plain Postgres (tests,
-- docker-compose). Created lazily by the API on the first authenticated request.
CREATE TABLE app_user (
    id           uuid PRIMARY KEY,
    display_name varchar(80)   NOT NULL,
    avatar_url   varchar(2048),
    created_at   timestamptz   NOT NULL DEFAULT now()
);

-- The API is the only database client. On Supabase, tables in "public" are also reachable
-- through the Data API (PostgREST) with the public anon key; RLS with no policies denies those
-- roles everything. The API connects as the table owner, which bypasses RLS.
-- Convention: every table gets this line.
ALTER TABLE app_user ENABLE ROW LEVEL SECURITY;

