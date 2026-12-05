# Database runbooks

One-off maintenance for the production database, kept next to the change that needed it. Each one is run by hand
as `doadmin`, never by Flyway.

## CLANS-308: clean up the log tables

[CLANS-308-cleanup.sql](CLANS-308-cleanup.sql) gives back the space the old purges left behind. On 2026-12-05 the
database was 31 GB, and about 28 GB of it was:

- 22 GB of `world_logs_metadata_realm_6`, nearly all of it metadata whose log was purged long ago. The old purge
  deleted world logs but never their metadata.
- 4.2 GB of dead space in `world_logs_realm_6`, around 14k live rows.
- Bloated indexes: `uuiditems_pkey` and `chunk_block_tagging_realm_6_realm_chunk_block_key_tag_key`.

From CLANS-308 on, the retention job deletes a log's metadata in the same statement as the log, so no new orphans
appear. Nothing in the script depends on that code, and the code doesn't depend on the script, so they can go in
either order. Running the script first leaves the job's first run little to do.

### Steps

Stop the realm 6 servers, then run the script one section at a time with
`psql "<doadmin connection string>" -v ON_ERROR_STOP=1`, reading each result before the next:

0. **Sizes before.** Note the database size and the largest tables and indexes.
1. **Purge world logs** older than 7 days. Their metadata is left for step 2.
2. **Rebuild `world_logs_metadata_realm_6`.** In one transaction, with both realm 6 partitions locked: copy the
   metadata of the remaining world logs into a new table, detach the old partition, rename, and attach the new one.
   Check the row counts it prints match and show no orphans, then `COMMIT`. Otherwise `ROLLBACK`, and nothing has
   changed. The old partition stays, detached, as `world_logs_metadata_realm_6_old`.
3. **Purge logs** past retention (7 days with no action, 90 days with one), 10,000 at a time, each batch committed.
4. **Purge activity snapshots** older than 30 days.
5. **Give the space back.** `VACUUM (FULL, ANALYZE)` on the purged tables, then `REINDEX INDEX CONCURRENTLY` on the
   two bloated indexes. `VACUUM FULL` locks each table while it rewrites it, so run it with the servers stopped, or
   use `pg_repack` if it's installed.
6. **Drop `world_logs_metadata_realm_6_old`** once the servers are back and `/worldlogger` shows metadata. This frees
   the 22 GB.
7. **Sizes after.** Compare with step 0 and add both to CLANS-308.
