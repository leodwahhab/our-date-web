-- Dates and routes (docs/plan-dates.md). The table is called date_plan, not "date": DATE is a
-- type name and an SQL keyword, and quoting it everywhere is error-prone.
--
-- Ownership: exactly one of
--   * couple_id      a couple's shared date. Both partners see and edit it (last write wins).
--                    Deleted with the couple; the leave flow first copies it for each member.
--   * owner_user_id  a personal date: made while solo, or the copy a person keeps after leaving.
--                    Only its owner sees it, even after they join a new couple.
CREATE TABLE date_plan (
    id            uuid         PRIMARY KEY,
    couple_id     uuid         REFERENCES couple (id) ON DELETE CASCADE,
    owner_user_id uuid         REFERENCES app_user (id) ON DELETE CASCADE,
    title         varchar(120) NOT NULL
        CONSTRAINT date_plan_title_check CHECK (char_length(btrim(title)) BETWEEN 1 AND 120),
    starts_at     timestamptz  NOT NULL,
    status        varchar(9)   NOT NULL DEFAULT 'PLANNED'
        CONSTRAINT date_plan_status_check CHECK (status IN ('PLANNED', 'DONE', 'CANCELLED')),
    travel_mode   varchar(8)   NOT NULL
        CONSTRAINT date_plan_travel_mode_check CHECK (travel_mode IN ('WALK', 'DRIVE', 'TRANSIT')),
    -- Who made it and who changed it last. Kept (as NULL) when that person deletes their account.
    created_by    uuid         REFERENCES app_user (id) ON DELETE SET NULL,
    updated_by    uuid         REFERENCES app_user (id) ON DELETE SET NULL,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT date_plan_one_owner_check CHECK ((couple_id IS NULL) <> (owner_user_id IS NULL))
);

CREATE INDEX date_plan_couple_idx ON date_plan (couple_id, starts_at) WHERE couple_id IS NOT NULL;
CREATE INDEX date_plan_owner_idx ON date_plan (owner_user_id, starts_at) WHERE owner_user_id IS NOT NULL;

-- The route: ordered stops (position 0, 1, 2, ...). Saving replaces the whole list. A place may
-- appear twice (e.g. back to where we started).
CREATE TABLE date_stop (
    date_id  uuid     NOT NULL REFERENCES date_plan (id) ON DELETE CASCADE,
    position smallint NOT NULL CONSTRAINT date_stop_position_check CHECK (position BETWEEN 0 AND 24),
    place_id uuid     NOT NULL REFERENCES place (id) ON DELETE CASCADE,
    CONSTRAINT date_stop_pkey PRIMARY KEY (date_id, position)
);

CREATE INDEX date_stop_place_idx ON date_stop (place_id);

-- Notes, one per author and date. Both partners read each other's notes on a shared date; leaving
-- copies only each person's own note into their personal copy ("partner-authored notes are
-- removed").
CREATE TABLE date_note (
    date_id    uuid        NOT NULL REFERENCES date_plan (id) ON DELETE CASCADE,
    author_id  uuid        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    body       text        NOT NULL
        CONSTRAINT date_note_body_check CHECK (char_length(body) BETWEEN 1 AND 2000),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT date_note_pkey PRIMARY KEY (date_id, author_id)
);

CREATE INDEX date_note_author_idx ON date_note (author_id);

-- V4 left visit.date_id without a foreign key. SET NULL, never CASCADE: the leave flow deletes the
-- couple's dates (after copying them) and visits must survive that.
ALTER TABLE visit ADD CONSTRAINT visit_date_id_fkey
    FOREIGN KEY (date_id) REFERENCES date_plan (id) ON DELETE SET NULL;
-- (visit_date_user_place_key from V4 already indexes visit.date_id as its leading column.)

-- Convention (V1): hide every table from the Supabase Data API.
ALTER TABLE date_plan ENABLE ROW LEVEL SECURITY;
ALTER TABLE date_stop ENABLE ROW LEVEL SECURITY;
ALTER TABLE date_note ENABLE ROW LEVEL SECURITY;
