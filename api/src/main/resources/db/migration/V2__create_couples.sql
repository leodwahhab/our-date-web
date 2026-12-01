-- Couples (docs/plan-couples.md). A couple has at most 2 members and a user is in at most one
-- couple. Rows only exist while the couple is active: leaving dissolves the couple and deletes
-- its rows (the leave flow copies what each person keeps first), so every couple_member row is
-- an active membership.

CREATE TABLE couple (
    id         uuid        PRIMARY KEY,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE couple_member (
    couple_id uuid        NOT NULL REFERENCES couple (id) ON DELETE CASCADE,
    user_id   uuid        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    -- 1 = the person who created the couple, 2 = the partner who joined. With the unique
    -- constraint below this caps a couple at 2 members even if the service check were bypassed.
    slot      smallint    NOT NULL CONSTRAINT couple_member_slot_check CHECK (slot IN (1, 2)),
    joined_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT couple_member_pkey PRIMARY KEY (couple_id, user_id),
    CONSTRAINT couple_member_couple_slot_key UNIQUE (couple_id, slot)
);

-- One active couple per user. All rows are active memberships (see above), so a plain unique
-- index on user_id is the "unique among active memberships" rule.
CREATE UNIQUE INDEX couple_member_one_couple_per_user ON couple_member (user_id);

-- At most one live invite per couple: regenerating replaces the row, so the old code stops
-- working. Single use: joining deletes it.
CREATE TABLE invite (
    code       varchar(16) PRIMARY KEY,
    couple_id  uuid        NOT NULL REFERENCES couple (id) ON DELETE CASCADE,
    created_by uuid        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    CONSTRAINT invite_one_per_couple UNIQUE (couple_id)
);

-- Convention (V1): hide every table from the Supabase Data API.
ALTER TABLE couple ENABLE ROW LEVEL SECURITY;
ALTER TABLE couple_member ENABLE ROW LEVEL SECURITY;
ALTER TABLE invite ENABLE ROW LEVEL SECURITY;
