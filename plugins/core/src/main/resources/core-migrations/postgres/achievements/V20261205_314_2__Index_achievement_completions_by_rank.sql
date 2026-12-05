-- flyway:executeInTransaction=false
-- get_client_achievement_ranks counts the players who completed an achievement earlier in the same season or realm.
-- The expressions must match the ones in that function. Client is included so the count reads only the index.
-- CONCURRENTLY keeps completions writable while it builds, and can't run in a transaction.
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_achievement_completions_rank
    ON achievement_completions (Namespace, Keyname, (COALESCE(Season, -1)), (COALESCE(Realm, -1)), Timestamp)
    INCLUDE (Client);
