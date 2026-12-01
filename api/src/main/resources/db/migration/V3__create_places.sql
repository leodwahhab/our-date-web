-- Places (docs/plan-places.md). A place row is created lazily the first time anyone interacts
-- with a provider place (POST /api/places) and is shared by everyone: it holds no personal data,
-- only the provider reference and a snapshot of what the provider said about it.
CREATE TABLE place (
    id                  uuid             PRIMARY KEY,
    provider            varchar(32)      NOT NULL,
    provider_id         varchar(128)     NOT NULL,
    name                varchar(300)     NOT NULL,
    lat                 double precision NOT NULL CONSTRAINT place_lat_check CHECK (lat BETWEEN -90 AND 90),
    lon                 double precision NOT NULL CONSTRAINT place_lon_check CHECK (lon BETWEEN -180 AND 180),
    -- PlaceCategory enum name (RESTAURANT, BAR, ..., OTHER).
    category            varchar(32)      NOT NULL,
    address             varchar(500),
    -- true once the snapshot came from the provider itself (details lookup) rather than from the
    -- client's copy of a search/POI result. Unverified snapshots are re-checked on later upserts.
    snapshot_verified   boolean          NOT NULL DEFAULT false,
    created_at          timestamptz      NOT NULL DEFAULT now(),
    snapshot_updated_at timestamptz      NOT NULL DEFAULT now(),
    CONSTRAINT place_provider_ref_key UNIQUE (provider, provider_id)
);

-- Per-user flags on a place: favorite and want-to-go are two independent toggles in one row.
-- A row exists only while at least one flag is on (the API deletes it when both are off).
-- Visibility: the owner and their current partner (computed at read time from couple_member),
-- so a partner sees flags set before the couple formed and stops seeing them after leaving.
CREATE TABLE user_place (
    user_id       uuid        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    place_id      uuid        NOT NULL REFERENCES place (id) ON DELETE CASCADE,
    favorite      boolean     NOT NULL DEFAULT false,
    want_to_go    boolean     NOT NULL DEFAULT false,
    favorited_at  timestamptz,
    want_to_go_at timestamptz,
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT user_place_pkey PRIMARY KEY (user_id, place_id)
);

CREATE INDEX user_place_place_id_idx ON user_place (place_id);

-- Convention (V1): hide every table from the Supabase Data API.
ALTER TABLE place ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_place ENABLE ROW LEVEL SECURITY;
