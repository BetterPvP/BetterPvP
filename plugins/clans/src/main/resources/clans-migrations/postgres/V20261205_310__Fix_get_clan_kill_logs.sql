-- V20251005_1 looked killer and victim names up by clients.uuid, a VARCHAR, against kills.killer and kills.victim,
-- which hold clients.id, so the function failed whenever it was called. Production was patched by hand; this brings
-- every database in line and replaces the two lookups per row with joins.
--
-- LANGUAGE sql has its body checked when it is created, so a bad join fails the migration instead of the menu.
-- The page of kills is chosen first and the names are joined afterwards, so a clan with a long history still reads
-- at most 1000 rows from clients. clans_kills_killer_clan_index and clans_kills_victim_clan_index (V20251005_1)
-- serve the clan filter.
CREATE OR REPLACE FUNCTION get_clan_kill_logs(p_clan_id BIGINT)
    RETURNS TABLE (
                      killer      BIGINT,
                      killer_name VARCHAR,
                      killer_clan BIGINT,
                      victim      BIGINT,
                      victim_name VARCHAR,
                      victim_clan BIGINT,
                      dominance   DOUBLE PRECISION,
                      time_val    BIGINT
                  )
    LANGUAGE sql
    STABLE
AS
$$
SELECT page.killer,
       killer_client.name,
       page.killer_clan,
       page.victim,
       victim_client.name,
       page.victim_clan,
       page.dominance,
       page.time
FROM (SELECT k.killer, k.victim, k.time, ck.killer_clan, ck.victim_clan, ck.dominance
      FROM clans_kills ck
               INNER JOIN kills k ON k.id = ck.kill_id
      WHERE ck.killer_clan = p_clan_id
         OR ck.victim_clan = p_clan_id
      ORDER BY k.time DESC
      LIMIT 1000) AS page
         LEFT JOIN clients killer_client ON killer_client.id = page.killer
         LEFT JOIN clients victim_client ON victim_client.id = page.victim
ORDER BY page.time DESC;
$$;
