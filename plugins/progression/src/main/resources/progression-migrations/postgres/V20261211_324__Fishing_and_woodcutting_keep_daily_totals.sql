-- progression_fishing and progression_woodcutting kept one row per fish and per log, about 590 MB in production's first
-- season, while every reader only wants a player's totals over a day, week, month or season. Each player now has one
-- row per UTC day instead.

CREATE TABLE IF NOT EXISTS progression_fishing_daily
(
    client         BIGINT      NOT NULL REFERENCES clients (id) ON DELETE CASCADE,
    season         SMALLINT    NOT NULL,
    day            DATE        NOT NULL,
    fish_count     INTEGER     NOT NULL,
    total_weight   BIGINT      NOT NULL,
    biggest_weight INTEGER     NOT NULL,
    biggest_type   VARCHAR(36) NOT NULL,
    PRIMARY KEY (client, season, day)
);

CREATE TABLE IF NOT EXISTS progression_woodcutting_daily
(
    client BIGINT   NOT NULL REFERENCES clients (id) ON DELETE CASCADE,
    season SMALLINT NOT NULL,
    day    DATE     NOT NULL,
    logs   BIGINT   NOT NULL,
    PRIMARY KEY (client, season, day)
);

-- The boards read one season from a given day on, which the primary key, led by the client, can't find.
CREATE INDEX IF NOT EXISTS idx_progression_fishing_daily_season_day ON progression_fishing_daily (season, day);
CREATE INDEX IF NOT EXISTS idx_progression_woodcutting_daily_season_day ON progression_woodcutting_daily (season, day);

-- The UTC day of an epoch-millis timestamp, as the servers count it.
CREATE OR REPLACE FUNCTION progression_utc_day(epoch_millis BIGINT)
    RETURNS DATE
    LANGUAGE sql
    IMMUTABLE STRICT PARALLEL SAFE
AS $$
    SELECT DATE '1970-01-01' + (epoch_millis / 86400000)::INTEGER
$$;

-- Servers still on the old code keep inserting until they restart. Holding off their writes until this commits means
-- none land in the old tables after their rows are summed; reads carry on.
LOCK TABLE progression_fishing, progression_woodcutting IN SHARE ROW EXCLUSIVE MODE;

INSERT INTO progression_fishing_daily (client, season, day, fish_count, total_weight, biggest_weight, biggest_type)
SELECT client,
       season,
       progression_utc_day(timestamp),
       COUNT(*),
       SUM(weight),
       MAX(weight),
       (ARRAY_AGG(type ORDER BY weight DESC, id))[1]
FROM progression_fishing
GROUP BY 1, 2, 3
ORDER BY 1, 2, 3;

-- amount may be null, which the old readers summed as nothing.
INSERT INTO progression_woodcutting_daily (client, season, day, logs)
SELECT client, season, progression_utc_day(timestamp), COALESCE(SUM(amount), 0)
FROM progression_woodcutting
GROUP BY 1, 2, 3
ORDER BY 1, 2, 3;

TRUNCATE progression_fishing, progression_woodcutting;

-- A catch or log an old server writes is added to its day instead, so nothing during the rollout is lost. The old
-- tables stay empty and are dropped once every server runs the new code.
CREATE OR REPLACE FUNCTION progression_fishing_forward()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS $$
BEGIN
    INSERT INTO progression_fishing_daily AS d (client, season, day, fish_count, total_weight, biggest_weight, biggest_type)
    VALUES (NEW.client, NEW.season, progression_utc_day(NEW.timestamp), 1, NEW.weight, NEW.weight, NEW.type)
    ON CONFLICT (client, season, day) DO UPDATE SET
        fish_count     = d.fish_count + 1,
        total_weight   = d.total_weight + EXCLUDED.total_weight,
        biggest_type   = CASE WHEN EXCLUDED.biggest_weight > d.biggest_weight THEN EXCLUDED.biggest_type ELSE d.biggest_type END,
        biggest_weight = GREATEST(d.biggest_weight, EXCLUDED.biggest_weight);
    RETURN NULL;
END;
$$;

CREATE OR REPLACE FUNCTION progression_woodcutting_forward()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS $$
BEGIN
    INSERT INTO progression_woodcutting_daily AS d (client, season, day, logs)
    VALUES (NEW.client, NEW.season, progression_utc_day(NEW.timestamp), COALESCE(NEW.amount, 0))
    ON CONFLICT (client, season, day) DO UPDATE SET logs = d.logs + EXCLUDED.logs;
    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS progression_fishing_forward ON progression_fishing;
CREATE TRIGGER progression_fishing_forward
    BEFORE INSERT ON progression_fishing
    FOR EACH ROW EXECUTE FUNCTION progression_fishing_forward();

DROP TRIGGER IF EXISTS progression_woodcutting_forward ON progression_woodcutting;
CREATE TRIGGER progression_woodcutting_forward
    BEFORE INSERT ON progression_woodcutting
    FOR EACH ROW EXECUTE FUNCTION progression_woodcutting_forward();

-- The new code reads the daily tables itself. An old server calling these gets an error, logs it and keeps the board
-- it last loaded until it restarts.
DROP FUNCTION IF EXISTS get_top_fishing_by_weight(INTEGER, DOUBLE PRECISION, INTEGER);
DROP FUNCTION IF EXISTS get_top_fishing_by_count(INTEGER, DOUBLE PRECISION, INTEGER);
DROP FUNCTION IF EXISTS get_client_fishing_weight(BIGINT, INTEGER, DOUBLE PRECISION);
DROP FUNCTION IF EXISTS get_client_fishing_count(BIGINT, INTEGER, DOUBLE PRECISION);
DROP FUNCTION IF EXISTS get_biggest_fish_caught(INTEGER, DOUBLE PRECISION, INTEGER);
DROP FUNCTION IF EXISTS get_biggest_fish_caught_by_client(BIGINT, INTEGER, DOUBLE PRECISION, INTEGER);
