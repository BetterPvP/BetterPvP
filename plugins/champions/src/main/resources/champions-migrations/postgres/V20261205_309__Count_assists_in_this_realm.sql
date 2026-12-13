-- Assists now count only this realm's kills, like kills and deaths. Each class's kills, deaths and assists are still
-- counted from this player's rows alone, and the left joins that a class always matched are inner joins.
CREATE OR REPLACE FUNCTION get_champions_data(
    client_uuid VARCHAR(36),
    realm_var INTEGER
)
    RETURNS TABLE(
                     class VARCHAR(20),
                     kills BIGINT,
                     deaths BIGINT,
                     assists BIGINT,
                     rating INTEGER,
                     killstreak INTEGER,
                     highest_killstreak INTEGER
                 )
    LANGUAGE plpgsql
AS $$
BEGIN
    RETURN QUERY
        SELECT cs.class,
               COALESCE(SUM(k.kills_count), 0)::BIGINT    AS kills,
               COALESCE(SUM(d.deaths_count), 0)::BIGINT   AS deaths,
               COALESCE(SUM(a.assists_count), 0)::BIGINT  AS assists,
               MAX(cs.rating)                             AS rating,
               MAX(cs.killstreak)                         AS killstreak,
               MAX(cs.highest_killstreak)                 AS highest_killstreak
        FROM champions_combat_stats AS cs
                 INNER JOIN clients AS c ON cs.client = c.id
                 LEFT JOIN LATERAL (SELECT ck.killer_class, COUNT(*) AS kills_count
                                    FROM kills AS kl
                                             INNER JOIN champions_kills AS ck ON ck.kill_id = kl.id
                                    WHERE kl.realm = realm_var::SMALLINT
                                      AND kl.killer = c.id
                                    GROUP BY ck.killer_class) AS k ON cs.class = k.killer_class
                 LEFT JOIN LATERAL (SELECT ck.victim_class, COUNT(*) AS deaths_count
                                    FROM kills AS kl
                                             INNER JOIN champions_kills AS ck ON ck.kill_id = kl.id
                                    WHERE kl.realm = realm_var::SMALLINT
                                      AND kl.victim = c.id
                                    GROUP BY ck.victim_class) AS d ON cs.class = d.victim_class
                 LEFT JOIN LATERAL (SELECT ckc.contributor_class, COUNT(*) AS assists_count
                                    FROM kill_contributions AS kc
                                             INNER JOIN kills AS kl ON kl.id = kc.kill_id
                                             INNER JOIN champions_kill_contributions AS ckc ON ckc.contribution_id = kc.id
                                    WHERE kc.contributor = c.id
                                      AND kl.realm = realm_var::SMALLINT
                                    GROUP BY ckc.contributor_class) AS a ON cs.class = a.contributor_class
        WHERE cs.realm = realm_var::SMALLINT
          AND c.uuid = client_uuid
          AND cs.valid = TRUE
        GROUP BY cs.class;
END;
$$;
