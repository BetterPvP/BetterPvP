-- flyway:executeInTransaction=false
-- uq_achievement_completions_completion starts with Client, so loading a player's completions uses it and this index
-- only costs writes now.
DROP INDEX CONCURRENTLY IF EXISTS idx_achievement_completions;
