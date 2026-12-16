-- flyway:executeInTransaction=false
-- idx_achievement_completions_rank starts with the same (Namespace, Keyname), so this index only costs writes now.
DROP INDEX CONCURRENTLY IF EXISTS idx_achievement_completions_total;
