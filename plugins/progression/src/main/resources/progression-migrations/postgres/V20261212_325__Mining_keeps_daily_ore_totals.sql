-- progression_mining was meant to hold each player's ores per season, but nothing ever wrote it, so the Total Ores Mined
-- board read an empty table. Mining now keeps one row per player, UTC day and block, like fishing and woodcutting.

CREATE TABLE IF NOT EXISTS progression_mining_daily
(
    client   BIGINT      NOT NULL REFERENCES clients (id) ON DELETE CASCADE,
    season   SMALLINT    NOT NULL,
    day      DATE        NOT NULL,
    material VARCHAR(36) NOT NULL,
    amount   BIGINT      NOT NULL,
    PRIMARY KEY (client, season, day, material)
);

-- The board reads one season from a given day on, which the primary key, led by the client, can't find.
CREATE INDEX IF NOT EXISTS idx_progression_mining_daily_season_day ON progression_mining_daily (season, day);

-- There is no history by day, only core's per-season count of each block a player broke: the vanilla MINE_BLOCK stat
-- in client_stat_totals, recorded once per break and wrapped with whichever clan the player was in at the time. Each
-- player's ores are summed across those clans and put on the first day of the season, so the season board is right at
-- once and the day, week and month boards start empty. Only the ores are loaded: the vanilla count also takes in blocks
-- players placed, which for stone and amethyst is most of it.
INSERT INTO progression_mining_daily (client, season, day, material, amount)
SELECT t.client, r.season, s.start, ore.material, SUM(t.stat)
FROM client_stat_totals t
         JOIN realms r ON r.id = t.realm
         JOIN seasons s ON s.id = r.season
         JOIN (VALUES ('COAL_ORE'), ('IRON_ORE'), ('COPPER_ORE'), ('GOLD_ORE'), ('REDSTONE_ORE'), ('LAPIS_ORE'),
                      ('DIAMOND_ORE'), ('EMERALD_ORE'), ('DEEPSLATE_COAL_ORE'), ('DEEPSLATE_IRON_ORE'),
                      ('DEEPSLATE_COPPER_ORE'), ('DEEPSLATE_GOLD_ORE'), ('DEEPSLATE_REDSTONE_ORE'),
                      ('DEEPSLATE_LAPIS_ORE'), ('DEEPSLATE_DIAMOND_ORE'), ('DEEPSLATE_EMERALD_ORE'),
                      ('GILDED_BLACKSTONE')) AS ore (material)
              ON ore.material = COALESCE(t.stat_data -> 'wrappedStat', t.stat_data) ->> 'material'
WHERE t.stat_type IN ('CLANS_WRAPPER', 'MINECRAFT')
  AND COALESCE(t.stat_data -> 'wrappedStat', t.stat_data) ->> 'statistic' = 'MINE_BLOCK'
  AND (t.stat_type = 'MINECRAFT' OR t.stat_data -> 'wrappedStat' ->> 'statType' = 'MINECRAFT')
GROUP BY 1, 2, 3, 4
ORDER BY 1, 2, 3, 4;

-- The new code reads the daily table itself. Every server is stopped while this runs, so nothing is kept for old ones.
DROP FUNCTION IF EXISTS get_top_mining_by_ore(INTEGER, INTEGER, TEXT[]);
DROP FUNCTION IF EXISTS get_client_ores_mined(BIGINT, INTEGER, TEXT[]);

-- Dropping the partitioned table drops its season partitions and indexes with it.
DROP TABLE IF EXISTS progression_mining;
