-- Counts only this player's kills, deaths and assists through the (realm, killer), (realm, victim) and
-- (contributor, kill_id) indexes, instead of grouping the whole realm's kills and then keeping one row.
-- Assists now count only this realm's kills, like kills and deaths.
CREATE OR REPLACE FUNCTION get_combat_data(client_uuid VARCHAR(36), realm_param INTEGER)
    RETURNS TABLE(kills INTEGER, deaths INTEGER, assists INTEGER, rating INTEGER, killstreak INTEGER, highest_killstreak INTEGER)
    LANGUAGE plpgsql
AS $$
BEGIN
    RETURN QUERY
        SELECT COALESCE(SUM((SELECT COUNT(*)
                             FROM kills AS kl
                             WHERE kl.realm = realm_param::SMALLINT
                               AND kl.killer = cs.client)), 0)::INTEGER AS kills,
               COALESCE(SUM((SELECT COUNT(*)
                             FROM kills AS kl
                             WHERE kl.realm = realm_param::SMALLINT
                               AND kl.victim = cs.client)), 0)::INTEGER AS deaths,
               COALESCE(SUM((SELECT COUNT(*)
                             FROM kill_contributions AS kc
                                      INNER JOIN kills AS kl ON kl.id = kc.kill_id
                             WHERE kc.contributor = cs.client
                               AND kl.realm = realm_param::SMALLINT)), 0)::INTEGER AS assists,
               MAX(cs.rating)             AS rating,
               MAX(cs.killstreak)         AS killstreak,
               MAX(cs.highest_killstreak) AS highest_killstreak
        FROM combat_stats AS cs
                 INNER JOIN clients AS c ON cs.client = c.id
        WHERE c.uuid = client_uuid
          AND cs.realm = realm_param
          AND cs.valid = TRUE;
END;
$$;
