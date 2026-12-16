-- client_stats keyed every total on (Client, Realm, StatType, StatData JSONB), so its primary key held a copy of every
-- row's JSON and was larger than the table. Totals move to client_stat_totals, keyed on a 64-bit hash of the type and
-- data instead. The type and data stay on the row: in production most of them belong to one player only, so a lookup
-- table would save little and cost every load a join.

-- The key of a stat. jsonb prints keys in a fixed order, so two equal jsonb values give the same key, just as they were
-- equal in the old primary key. sha256 rather than md5, which a FIPS build of Postgres refuses.
CREATE OR REPLACE FUNCTION stat_key(stat_type VARCHAR, stat_data JSONB)
    RETURNS BIGINT
    LANGUAGE sql
    IMMUTABLE STRICT PARALLEL SAFE
AS $$
    SELECT ('x' || encode(substr(sha256(convert_to(stat_type || ':' || stat_data::text, 'UTF8')), 1, 8), 'hex'))::bit(64)::bigint
$$;

-- Keys come after the copy, which is faster than keeping an index up to date row by row. Every flush adds to stat, which
-- no index covers, so free room on each page lets the update stay on its page without a new index entry.
CREATE TABLE IF NOT EXISTS client_stat_totals (
    client      BIGINT          NOT NULL,
    realm       INTEGER         NOT NULL,
    stat_key    BIGINT          NOT NULL,
    stat_type   VARCHAR(127)    NOT NULL,
    stat_data   JSONB           NOT NULL DEFAULT '{}',
    stat        BIGINT          NOT NULL
) WITH (fillfactor = 90);

-- Servers still on the old code keep writing to client_stats until they restart. Holding off their writes until this
-- commits means none land in the old table after its rows are copied; reads, and so player loads, carry on.
LOCK TABLE client_stats IN SHARE ROW EXCLUSIVE MODE;

-- In key order, so each player's totals sit together and a load reads them in a run of pages. Two stats of one player
-- with the same key would fail the primary key below rather than be merged.
INSERT INTO client_stat_totals (client, realm, stat_key, stat_type, stat_data, stat)
SELECT client, realm, stat_key(stattype, statdata), stattype, statdata, stat
FROM client_stats
ORDER BY 1, 2, 3;

ALTER TABLE client_stat_totals
    ADD CONSTRAINT pk_client_stat_totals PRIMARY KEY (client, realm, stat_key),
    ADD CONSTRAINT fk_client_stat_totals_client FOREIGN KEY (client) REFERENCES clients(id),
    ADD CONSTRAINT fk_client_stat_totals_realm FOREIGN KEY (realm) REFERENCES realms(id);

TRUNCATE client_stats;

-- A gain an old server writes to client_stats is added to the new totals instead, so nothing counted during the
-- rollout is lost. client_stats stays empty and can be dropped once every server runs the new code.
CREATE OR REPLACE FUNCTION client_stats_forward()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS $$
BEGIN
    INSERT INTO client_stat_totals (client, realm, stat_key, stat_type, stat_data, stat)
    VALUES (NEW.client, NEW.realm, stat_key(NEW.stattype, NEW.statdata), NEW.stattype, NEW.statdata, NEW.stat)
    ON CONFLICT (client, realm, stat_key) DO UPDATE SET stat = client_stat_totals.stat + EXCLUDED.stat;

    RETURN NULL;
END;
$$;

-- Dropped only when it is there: DROP TRIGGER IF EXISTS logs that the trigger for relation client_stats does not exist,
-- which the startup smoke test counts as a missing table.
DO
$$
    BEGIN
        IF EXISTS (SELECT 1 FROM pg_trigger WHERE tgname = 'client_stats_forward' AND tgrelid = 'client_stats'::regclass) THEN
            DROP TRIGGER client_stats_forward ON client_stats;
        END IF;
    END
$$;
CREATE TRIGGER client_stats_forward
    BEFORE INSERT ON client_stats
    FOR EACH ROW EXECUTE FUNCTION client_stats_forward();

-- Plain SQL and STABLE, so the planner inlines it and streams the rows. The plpgsql version gathered every row first,
-- which for a player with 200k stats spilled 80 MB to disk on each load.
CREATE OR REPLACE FUNCTION get_client_stats(
    client_param BIGINT
)
    RETURNS TABLE(
        Realm Integer,
        StatType VARCHAR(127),
        Data JSONB,
        Stat BIGINT
            )
    LANGUAGE sql
    STABLE
AS $$
    SELECT
        t.realm,
        t.stat_type,
        t.stat_data
            || CASE
                WHEN gd.id IS NOT NULL THEN
                    jsonb_build_object(
                        'gameName', gd.Game,
                        'mapName',  gd.Map,
                        'teamName', COALESCE(gt.Team, 'UNKNOWN')
                    )
                ELSE '{}'::jsonb
            END,
        t.stat
    FROM client_stat_totals t
    LEFT JOIN game_data gd
        ON gd.id = (t.stat_data ->> 'gameId')::bigint
    LEFT JOIN game_teams gt
        ON gt.id = gd.id
        AND gt.client = t.client
    WHERE t.client = client_param
$$;
