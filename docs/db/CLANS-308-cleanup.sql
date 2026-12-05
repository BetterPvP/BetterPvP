-- CLANS-308: one-off cleanup of log tables on production.
--
-- Run as doadmin with psql, in a maintenance window, with the realm 6 servers stopped. Run it one section at a time
-- and read each result before going on; docs/db/README.md explains each step. Nothing here depends on the CLANS-308
-- code, and the code depends on none of it, so it can run before or after that rolls out.
--
--   psql "<doadmin connection string>" -v ON_ERROR_STOP=1
--
-- Retention matches the job's defaults: world logs 7 days, logs with no action 7 days, logs with an action 90 days,
-- activity snapshots 30 days.

\timing on
\pset footer off

-- 0. Sizes before ---------------------------------------------------------------------------------------------------

SELECT pg_size_pretty(pg_database_size(current_database())) AS database_size;

SELECT c.relname, pg_size_pretty(pg_total_relation_size(c.oid)) AS total, c.reltuples::bigint AS est_rows
FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'public' AND c.relkind IN ('r', 'i')
ORDER BY pg_total_relation_size(c.oid) DESC
LIMIT 15;

SELECT pg_size_pretty(pg_relation_size('uuiditems_pkey')) AS uuiditems_pkey,
       pg_size_pretty(pg_relation_size('chunk_block_tagging_realm_6_realm_chunk_block_key_tag_key')) AS block_tag_key;

-- 1. Purge world logs past 7 days, with their metadata ---------------------------------------------------------------
-- Small: realm 6 holds about 14k world logs. The metadata of logs deleted here is dropped by step 2.

DELETE FROM world_logs WHERE time <= (extract(epoch FROM now() - interval '7 days') * 1000)::bigint;

-- 2. Rebuild world_logs_metadata_realm_6 with only the rows that still have a log -------------------------------------
-- Copies the few live rows into a new table and swaps it in, instead of deleting 22 GB of orphans row by row. The
-- old partition is kept, detached, until step 6 drops it. The copy reads from world_logs_realm_6 through the metadata
-- primary key, so it never scans the 22 GB.

BEGIN;
SET LOCAL lock_timeout = '10s';
LOCK TABLE world_logs_realm_6, world_logs_metadata_realm_6 IN EXCLUSIVE MODE;

CREATE TABLE world_logs_metadata_realm_6_new (LIKE world_logs_metadata_realm_6 INCLUDING ALL);
-- Lets ATTACH skip scanning the new table to prove it belongs in the partition
ALTER TABLE world_logs_metadata_realm_6_new ADD CONSTRAINT realm_6 CHECK (realm = 6);

INSERT INTO world_logs_metadata_realm_6_new
SELECT m.*
FROM world_logs_realm_6 w
JOIN world_logs_metadata_realm_6 m ON m.log_id = w.id AND m.realm = 6;

ALTER TABLE world_logs_metadata DETACH PARTITION world_logs_metadata_realm_6;
ALTER TABLE world_logs_metadata_realm_6 RENAME TO world_logs_metadata_realm_6_old;
ALTER TABLE world_logs_metadata_realm_6_new RENAME TO world_logs_metadata_realm_6;
ALTER TABLE world_logs_metadata ATTACH PARTITION world_logs_metadata_realm_6 FOR VALUES IN (6);
ALTER TABLE world_logs_metadata_realm_6 DROP CONSTRAINT realm_6;

-- Expect the same count twice, and no orphans
SELECT (SELECT count(*) FROM world_logs_metadata_realm_6) AS metadata_rows,
       (SELECT count(*) FROM world_logs_realm_6 w JOIN world_logs_metadata_realm_6_old m ON m.log_id = w.id) AS expected,
       (SELECT count(*) FROM world_logs_metadata_realm_6 m
        WHERE NOT EXISTS (SELECT 1 FROM world_logs_realm_6 w WHERE w.id = m.log_id)) AS orphans;

-- If the counts don't match, run ROLLBACK instead and nothing has changed
COMMIT;

-- Other realms' metadata partitions. Anything orphaned here is small; leave it to a later run if it isn't
SELECT m.realm, count(*) AS orphans
FROM world_logs_metadata m
WHERE m.realm <> 6 AND NOT EXISTS (SELECT 1 FROM world_logs w WHERE w.id = m.log_id AND w.realm = m.realm)
GROUP BY m.realm;

-- 3. Purge logs past retention, in batches -----------------------------------------------------------------------
-- Each batch commits on its own, so locks stay short and the WAL is written a little at a time. logs_context goes
-- with its log through its cascading key.

DO $$
DECLARE
    plain_cutoff  bigint := (extract(epoch FROM now() - interval '7 days') * 1000)::bigint;
    action_cutoff bigint := (extract(epoch FROM now() - interval '90 days') * 1000)::bigint;
    deleted       bigint;
BEGIN
    LOOP
        DELETE FROM logs WHERE id IN (
            SELECT id FROM logs
            WHERE log_time <= plain_cutoff AND (action IS NULL OR action = '' OR log_time <= action_cutoff)
            LIMIT 10000);
        GET DIAGNOSTICS deleted = ROW_COUNT;
        COMMIT;
        RAISE NOTICE 'deleted % logs', deleted;
        EXIT WHEN deleted < 10000;
        PERFORM pg_sleep(0.2);
    END LOOP;
END $$;

-- 4. Purge activity snapshots past 30 days ---------------------------------------------------------------------------

DELETE FROM player_activity_snapshots
WHERE recorded_at <= (extract(epoch FROM now() - interval '30 days') * 1000)::bigint;

-- 5. Give the space back ---------------------------------------------------------------------------------------------
-- VACUUM FULL rewrites each table and its indexes, holding an exclusive lock while it does. world_logs_realm_6 is 4.2
-- GB of dead space around 14k rows, so it takes seconds. If pg_repack is installed, `pg_repack -t <table>` does the
-- same without the long lock.

VACUUM (FULL, ANALYZE) world_logs_realm_6;
VACUUM (FULL, ANALYZE) logs;
VACUUM (FULL, ANALYZE) logs_context;
VACUUM (FULL, ANALYZE) player_activity_snapshots;

-- Bloated indexes on tables that are otherwise fine. CONCURRENTLY can't run in a transaction, so not inside BEGIN.
REINDEX INDEX CONCURRENTLY uuiditems_pkey;
REINDEX INDEX CONCURRENTLY chunk_block_tagging_realm_6_realm_chunk_block_key_tag_key;

-- 6. Drop the old metadata partition --------------------------------------------------------------------------------
-- Once the servers are back and /worldlogger shows metadata, the 22 GB can go.

DROP TABLE world_logs_metadata_realm_6_old;

-- 7. Sizes after -----------------------------------------------------------------------------------------------------

SELECT pg_size_pretty(pg_database_size(current_database())) AS database_size;

SELECT c.relname, pg_size_pretty(pg_total_relation_size(c.oid)) AS total, c.reltuples::bigint AS est_rows
FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'public' AND c.relkind IN ('r', 'i')
ORDER BY pg_total_relation_size(c.oid) DESC
LIMIT 15;

SELECT pg_size_pretty(pg_relation_size('uuiditems_pkey')) AS uuiditems_pkey,
       pg_size_pretty(pg_relation_size('chunk_block_tagging_realm_6_realm_chunk_block_key_tag_key')) AS block_tag_key;
