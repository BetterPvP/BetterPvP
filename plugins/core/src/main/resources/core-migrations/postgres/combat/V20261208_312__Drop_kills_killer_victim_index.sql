-- flyway:executeInTransaction=false
-- Nothing looks kills up by killer and victim together. Per-killer counts already use idx_kills_killer (realm, killer),
-- which is a third of the size, so this index only costs writes. CONCURRENTLY can't run in a transaction.
DROP INDEX CONCURRENTLY IF EXISTS idx_kills_killer_victim;
