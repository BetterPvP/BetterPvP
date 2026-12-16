-- flyway:executeInTransaction=false
-- idx_kill_contributions_contributor_kill (contributor, kill_id) answers every lookup by contributor, index-only.
DROP INDEX CONCURRENTLY IF EXISTS idx_kill_contributions_contributor;
