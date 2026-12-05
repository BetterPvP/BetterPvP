-- flyway:executeInTransaction=false
-- A player completes each achievement once per season or realm, and servers insert with ON CONFLICT DO NOTHING, so a
-- completion saved twice, by one server or by two holding the same player, keeps the first row. CONCURRENTLY keeps
-- completions writable while it builds, and can't run in a transaction.
CREATE UNIQUE INDEX CONCURRENTLY IF NOT EXISTS uq_achievement_completions_completion
    ON achievement_completions (Client, Namespace, Keyname, (COALESCE(Season, -1)), (COALESCE(Realm, -1)));
