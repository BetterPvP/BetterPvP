-- A completion was saved again for every stat change that came while its first save was still running, so some
-- players have the same completion hundreds of times. Keep the earliest of each, the one their rank is counted from,
-- so the unique index that follows can be built. V20261205_314 moved season and realm onto the completion.
DELETE FROM achievement_completions
WHERE Id IN (SELECT Id
             FROM (SELECT Id,
                          ROW_NUMBER() OVER (PARTITION BY Client, Namespace, Keyname, COALESCE(Season, -1),
                              COALESCE(Realm, -1) ORDER BY Timestamp, Id) AS n
                   FROM achievement_completions) ranked
             WHERE n > 1);
