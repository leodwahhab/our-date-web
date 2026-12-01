-- Visits (docs/plan-visits.md): "we've been here". A visit belongs to one user; it is never copied
-- to the partner. Each partner has their own row for a visit they made together.
--
-- Visibility (computed at read time, nothing is copied or rewritten on leave):
--   * the owner always sees their visits;
--   * the owner's partner sees a visit iff with_partner = true AND couple_id is the couple both of
--     them are in right now. Leaving dissolves the couple (its rows are deleted and a new couple
--     gets a new id), so a joint visit stops being visible to the ex-partner and never becomes
--     visible to a future partner.
CREATE TABLE visit (
    id                   uuid        PRIMARY KEY,
    user_id              uuid        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    place_id             uuid        NOT NULL REFERENCES place (id) ON DELETE CASCADE,
    -- Optional, possibly partial past date: "2024" (YEAR), "March 2024" (MONTH) or a day (DAY).
    -- Stored as the first day of the period plus its precision, so it sorts naturally.
    visited_on           date,
    visited_on_precision varchar(5)
        CONSTRAINT visit_visited_on_precision_check CHECK (visited_on_precision IN ('DAY', 'MONTH', 'YEAR')),
    -- "We went together", as the owner said it. Kept after leaving (it's their history), but it
    -- only makes the visit visible to the partner of the couple recorded in couple_id.
    with_partner         boolean     NOT NULL DEFAULT false,
    -- The couple the owner was in when they said "with my partner". No foreign key on purpose:
    -- the couple row is deleted when it dissolves, and the stale id then matches nobody.
    couple_id            uuid,
    rating               smallint
        CONSTRAINT visit_rating_check CHECK (rating BETWEEN 1 AND 5),
    -- Couple-private: shown to the partner on joint visits only.
    note                 text
        CONSTRAINT visit_note_length_check CHECK (char_length(note) <= 2000),
    -- Set when a confirmed date created this visit (docs/plan-dates.md). The dates plan adds the
    -- foreign key; until then it is a plain id.
    date_id              uuid,
    created_at           timestamptz NOT NULL DEFAULT now(),
    updated_at           timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT visit_visited_on_pair_check CHECK ((visited_on IS NULL) = (visited_on_precision IS NULL)),
    -- A partial date is normalized to the first day of its month / year.
    CONSTRAINT visit_visited_on_normalized_check CHECK (
        visited_on_precision IS DISTINCT FROM 'MONTH' OR extract(day FROM visited_on) = 1),
    CONSTRAINT visit_visited_on_year_normalized_check CHECK (
        visited_on_precision IS DISTINCT FROM 'YEAR'
        OR (extract(day FROM visited_on) = 1 AND extract(month FROM visited_on) = 1)),
    CONSTRAINT visit_with_partner_couple_check CHECK (with_partner = (couple_id IS NOT NULL))
);

CREATE INDEX visit_user_place_idx ON visit (user_id, place_id);
CREATE INDEX visit_place_id_idx ON visit (place_id);
CREATE INDEX visit_couple_id_idx ON visit (couple_id) WHERE couple_id IS NOT NULL;
-- Confirming a date creates at most one visit per person per place of that date (idempotent).
CREATE UNIQUE INDEX visit_date_user_place_key ON visit (date_id, user_id, place_id) WHERE date_id IS NOT NULL;

-- Convention (V1): hide every table from the Supabase Data API.
ALTER TABLE visit ENABLE ROW LEVEL SECURITY;
