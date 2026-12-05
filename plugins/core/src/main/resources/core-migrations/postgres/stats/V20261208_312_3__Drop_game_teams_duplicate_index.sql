-- flyway:executeInTransaction=false
-- IDX_Teams is (Id, Client), the same columns as the primary key.
DROP INDEX CONCURRENTLY IF EXISTS idx_teams;
