-- A completion's season or realm moves onto the completion itself, so one index can rank and count it. The side
-- tables stay until every server runs the new code: servers still on the old code write there, and the triggers copy
-- what they write onto the completion.
ALTER TABLE achievement_completions
    ADD COLUMN IF NOT EXISTS Season SMALLINT REFERENCES seasons (id),
    ADD COLUMN IF NOT EXISTS Realm  SMALLINT REFERENCES realms (id);

UPDATE achievement_completions ac
SET Season = acs.Season
FROM achievement_completions_season acs
WHERE acs.Id = ac.Id
  AND ac.Season IS NULL;

UPDATE achievement_completions ac
SET Realm = acr.Realm
FROM achievement_completions_realm acr
WHERE acr.Id = ac.Id
  AND ac.Realm IS NULL;

CREATE OR REPLACE FUNCTION copy_achievement_completion_season() RETURNS trigger
    LANGUAGE plpgsql
AS $$
BEGIN
    UPDATE achievement_completions SET Season = NEW.Season WHERE Id = NEW.Id;
    RETURN NULL;
END;
$$;

CREATE OR REPLACE FUNCTION copy_achievement_completion_realm() RETURNS trigger
    LANGUAGE plpgsql
AS $$
BEGIN
    UPDATE achievement_completions SET Realm = NEW.Realm WHERE Id = NEW.Id;
    RETURN NULL;
END;
$$;

CREATE OR REPLACE TRIGGER achievement_completions_season_copy
    AFTER INSERT ON achievement_completions_season
    FOR EACH ROW EXECUTE FUNCTION copy_achievement_completion_season();

CREATE OR REPLACE TRIGGER achievement_completions_realm_copy
    AFTER INSERT ON achievement_completions_realm
    FOR EACH ROW EXECUTE FUNCTION copy_achievement_completion_realm();

CREATE OR REPLACE FUNCTION get_achievement_completions(client_param BIGINT)
    RETURNS TABLE
            (
                Id           BIGINT,
                Client       BIGINT,
                Namespace    VARCHAR(255),
                Keyname      VARCHAR(255),
                TimeAchieved TIMESTAMP,
                Season       SMALLINT,
                Realm        SMALLINT
            )
    LANGUAGE plpgsql
AS $$
BEGIN
    RETURN QUERY
        SELECT ac.Id, ac.Client, ac.Namespace, ac.Keyname, ac.Timestamp, ac.Season, ac.Realm
        FROM achievement_completions ac
        WHERE ac.Client = client_param;
END;
$$;

-- A player's rank in an achievement is how many other players completed it before them, in the same season or realm
-- when it has one. Players are counted once, because some players have the same completion saved many times. Each
-- count seeks idx_achievement_completions_rank, which repeats the COALESCE expressions below, so keep them in step.
-- STABLE lets the planner inline the function, so EXPLAIN on a call shows this plan.
CREATE OR REPLACE FUNCTION get_client_achievement_ranks(client_param BIGINT)
    RETURNS TABLE
            (
                Namespace VARCHAR(255),
                Keyname   VARCHAR(255),
                Rank      BIGINT,
                Season    SMALLINT,
                Realm     SMALLINT
            )
    LANGUAGE sql
    STABLE
AS $$
    WITH mine AS (
        SELECT ac.Namespace, ac.Keyname, ac.Season, ac.Realm, MIN(ac.Timestamp) AS CompletedAt
        FROM achievement_completions ac
        WHERE ac.Client = client_param
        GROUP BY ac.Namespace, ac.Keyname, ac.Season, ac.Realm
    )
    SELECT m.Namespace,
           m.Keyname,
           (SELECT COUNT(DISTINCT prev.Client)
            FROM achievement_completions prev
            WHERE prev.Namespace = m.Namespace
              AND prev.Keyname = m.Keyname
              AND COALESCE(prev.Season, -1) = COALESCE(m.Season, -1)
              AND COALESCE(prev.Realm, -1) = COALESCE(m.Realm, -1)
              AND prev.Timestamp < m.CompletedAt) AS Rank,
           m.Season,
           m.Realm
    FROM mine m;
$$;

CREATE OR REPLACE FUNCTION get_total_achievement_completions()
    RETURNS TABLE
            (
                Namespace VARCHAR(255),
                Keyname   VARCHAR(255),
                Total     BIGINT,
                Season    SMALLINT,
                Realm     SMALLINT
            )
    LANGUAGE sql
    STABLE
AS $$
    -- Counted once per player, like the ranks. Servers read this once at startup and keep the totals in memory.
    SELECT d.Namespace, d.Keyname, COUNT(*) AS Total, d.Season, d.Realm
    FROM (SELECT DISTINCT ac.Namespace, ac.Keyname, ac.Season, ac.Realm, ac.Client
          FROM achievement_completions ac) d
    GROUP BY d.Namespace, d.Keyname, d.Season, d.Realm;
$$;
