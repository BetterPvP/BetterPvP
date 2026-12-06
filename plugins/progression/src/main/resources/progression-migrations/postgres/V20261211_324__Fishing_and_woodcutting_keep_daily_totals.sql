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

-- Every server is stopped while this runs, so the raw rows are summed and dropped in one go, with no old server left to
-- write to them. A day is the UTC day of the epoch-millis timestamp, as the servers count it.
INSERT INTO progression_fishing_daily (client, season, day, fish_count, total_weight, biggest_weight, biggest_type)
SELECT client,
       season,
       DATE '1970-01-01' + (timestamp / 86400000)::INTEGER,
       COUNT(*),
       SUM(weight),
       MAX(weight),
       (ARRAY_AGG(type ORDER BY weight DESC, id))[1]
FROM progression_fishing
GROUP BY 1, 2, 3
ORDER BY 1, 2, 3;

-- amount may be null, which the old readers summed as nothing.
INSERT INTO progression_woodcutting_daily (client, season, day, logs)
SELECT client, season, DATE '1970-01-01' + (timestamp / 86400000)::INTEGER, COALESCE(SUM(amount), 0)
FROM progression_woodcutting
GROUP BY 1, 2, 3
ORDER BY 1, 2, 3;

-- The new code reads the daily tables itself.
DROP FUNCTION IF EXISTS get_top_fishing_by_weight(INTEGER, DOUBLE PRECISION, INTEGER);
DROP FUNCTION IF EXISTS get_top_fishing_by_count(INTEGER, DOUBLE PRECISION, INTEGER);
DROP FUNCTION IF EXISTS get_client_fishing_weight(BIGINT, INTEGER, DOUBLE PRECISION);
DROP FUNCTION IF EXISTS get_client_fishing_count(BIGINT, INTEGER, DOUBLE PRECISION);
DROP FUNCTION IF EXISTS get_biggest_fish_caught(INTEGER, DOUBLE PRECISION, INTEGER);
DROP FUNCTION IF EXISTS get_biggest_fish_caught_by_client(BIGINT, INTEGER, DOUBLE PRECISION, INTEGER);

-- Dropping the partitioned tables drops their season partitions and indexes with them.
DROP TABLE progression_fishing, progression_woodcutting;
