-- client_stats keyed every total on (Client, Realm, StatType, StatData JSONB), so each row held its type and JSON twice,
-- once in the heap and once in the primary key. Most rows share a definition (a clan, dungeon or game plus the stat it
-- wraps), so each definition is now stored once and totals point at it by a 64-bit key.

-- The key of a definition. jsonb prints keys in a fixed order, so two equal jsonb values give the same key, just as
-- they were equal in the old primary key. sha256 rather than md5, which a FIPS build of Postgres refuses.
CREATE OR REPLACE FUNCTION stat_key(stat_type VARCHAR, stat_data JSONB)
    RETURNS BIGINT
    LANGUAGE sql
    IMMUTABLE STRICT PARALLEL SAFE
AS $$
    SELECT ('x' || encode(substr(sha256(convert_to(stat_type || ':' || stat_data::text, 'UTF8')), 1, 8), 'hex'))::bit(64)::bigint
$$;

CREATE TABLE IF NOT EXISTS stat_definitions (
    id          BIGINT          PRIMARY KEY,
    stat_type   VARCHAR(127)    NOT NULL,
    stat_data   JSONB           NOT NULL DEFAULT '{}'
);

-- Keys come after the copy, which is faster than keeping an index up to date row by row. Every flush adds to stat, which
-- no index covers, so free room on each page lets the update stay on its page without a new index entry.
CREATE TABLE IF NOT EXISTS client_stat_totals (
    client      BIGINT          NOT NULL,
    realm       INTEGER         NOT NULL,
    stat_id     BIGINT          NOT NULL,
    stat        BIGINT          NOT NULL
) WITH (fillfactor = 90);

-- Servers still on the old code keep writing to client_stats until they restart. Holding off their writes until this
-- commits means none land in the old table after its rows are copied; reads, and so player loads, carry on.
LOCK TABLE client_stats IN SHARE ROW EXCLUSIVE MODE;

INSERT INTO stat_definitions (id, stat_type, stat_data)
SELECT stat_key(stattype, statdata), stattype, statdata
FROM (SELECT DISTINCT stattype, statdata FROM client_stats) definitions
ON CONFLICT (id) DO NOTHING;

-- In key order, so each player's totals sit together and a load reads a few pages rather than one per stat
INSERT INTO client_stat_totals (client, realm, stat_id, stat)
SELECT client, realm, stat_key(stattype, statdata), sum(stat)
FROM client_stats
GROUP BY 1, 2, 3
ORDER BY 1, 2, 3;

ALTER TABLE client_stat_totals
    ADD CONSTRAINT pk_client_stat_totals PRIMARY KEY (client, realm, stat_id),
    ADD CONSTRAINT fk_client_stat_totals_client FOREIGN KEY (client) REFERENCES clients(id),
    ADD CONSTRAINT fk_client_stat_totals_realm FOREIGN KEY (realm) REFERENCES realms(id),
    ADD CONSTRAINT fk_client_stat_totals_stat FOREIGN KEY (stat_id) REFERENCES stat_definitions(id);

TRUNCATE client_stats;

-- A gain an old server writes to client_stats is added to the new totals instead, so nothing counted during the
-- rollout is lost. client_stats stays empty and can be dropped once every server runs the new code.
CREATE OR REPLACE FUNCTION client_stats_forward()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS $$
BEGIN
    INSERT INTO stat_definitions (id, stat_type, stat_data)
    VALUES (stat_key(NEW.stattype, NEW.statdata), NEW.stattype, NEW.statdata)
    ON CONFLICT (id) DO NOTHING;

    INSERT INTO client_stat_totals (client, realm, stat_id, stat)
    VALUES (NEW.client, NEW.realm, stat_key(NEW.stattype, NEW.statdata), NEW.stat)
    ON CONFLICT (client, realm, stat_id) DO UPDATE SET stat = client_stat_totals.stat + EXCLUDED.stat;

    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS client_stats_forward ON client_stats;
CREATE TRIGGER client_stats_forward
    BEFORE INSERT ON client_stats
    FOR EACH ROW EXECUTE FUNCTION client_stats_forward();

CREATE OR REPLACE FUNCTION get_client_stats(
    client_param BIGINT
)
    RETURNS TABLE(
        Realm Integer,
        StatType VARCHAR(127),
        Data JSONB,
        Stat BIGINT
            ) LANGUAGE plpgsql
AS $$
BEGIN
    RETURN QUERY
    SELECT
        t.realm,
        d.stat_type,
        d.stat_data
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
    JOIN stat_definitions d
        ON d.id = t.stat_id
    LEFT JOIN game_data gd
        ON gd.id = (d.stat_data ->> 'gameId')::bigint
    LEFT JOIN game_teams gt
        ON gt.id = gd.id
        AND gt.client = t.client
    WHERE t.client = client_param;
END;
$$;
