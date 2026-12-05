-- This index is (client, season, material), the same columns as the primary key. progression_mining is partitioned,
-- and Postgres can't drop a partitioned index CONCURRENTLY. The partitions are small, so the lock is brief.
DROP INDEX IF EXISTS idx_progression_mining_client_season_material;
