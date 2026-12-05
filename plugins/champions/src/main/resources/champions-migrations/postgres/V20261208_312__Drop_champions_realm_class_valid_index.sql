-- flyway:executeInTransaction=false
-- Each leaderboard index is (realm, class, valid, <metric> DESC), so this one's columns are already their prefix.
DROP INDEX CONCURRENTLY IF EXISTS idx_champions_combat_stats_realm_class_valid;
