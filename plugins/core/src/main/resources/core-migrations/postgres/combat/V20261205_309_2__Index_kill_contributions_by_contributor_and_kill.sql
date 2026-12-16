-- flyway:executeInTransaction=false
-- get_combat_data and get_champions_data find a player's assists by contributor and then look up each kill's realm.
-- With kill_id in the key that first step is an index-only scan. CONCURRENTLY can't run in a transaction.
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_kill_contributions_contributor_kill ON kill_contributions (contributor, kill_id);
