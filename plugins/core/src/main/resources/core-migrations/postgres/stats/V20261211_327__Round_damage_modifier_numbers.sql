-- A damage modifier's number is part of its stat, and skills like Overwhelm add an amount that changes with every hit,
-- so nearly every hit became a total of its own: 1.08M of production's 2.01M stat rows, most of them counted once. The
-- game now keeps two decimals of the number. This rounds the stored numbers the same way and adds up the totals that
-- become the same stat, so new hits add to them. No count is lost: only totals that round to the same stat are summed.

-- The number sits at the top of a DAMAGE_MODIFIER, one level down in CLANS_WRAPPER and GAME_WRAPPER, and two in
-- DUNGEON_WRAPPER. jsonb keeps a number's scale (1.50 stays 1.50), so trim_scale writes 1.5, the form the game sends;
-- otherwise the key would differ from the one a new hit makes.
CREATE FUNCTION pg_temp.round_damage_operand(d JSONB) RETURNS JSONB
    LANGUAGE plpgsql
    IMMUTABLE
AS $$
BEGIN
    IF d ? 'wrappedStat' THEN
        RETURN jsonb_set(d, '{wrappedStat}', pg_temp.round_damage_operand(d -> 'wrappedStat'));
    ELSIF jsonb_typeof(d -> 'damageOperand') = 'number' THEN
        RETURN jsonb_set(d, '{damageOperand}', to_jsonb(trim_scale(round((d ->> 'damageOperand')::NUMERIC, 2))));
    END IF;
    RETURN d;
END
$$;

-- Servers still on the old code would add to a total after it was copied. Holding off their writes until this commits
-- loses none of them; reads, and so player loads, carry on until the swap.
LOCK TABLE client_stat_totals IN SHARE ROW EXCLUSIVE MODE;

-- A new table gives the space of the merged rows back, which deleting them would not. Keys come after the copy, which is
-- faster than keeping them up to date row by row, and the rows go in key order so each player's totals sit together.
CREATE TABLE client_stat_totals_rounded (LIKE client_stat_totals INCLUDING DEFAULTS) WITH (fillfactor = 90);

INSERT INTO client_stat_totals_rounded (client, realm, stat_key, stat_type, stat_data, stat)
SELECT client, realm, stat_key(stat_type, data), stat_type, data, sum(stat)
FROM (SELECT client,
             realm,
             stat_type,
             stat,
             CASE
                 WHEN jsonb_path_exists(stat_data, 'strict $.**.damageOperand')
                     THEN pg_temp.round_damage_operand(stat_data)
                 ELSE stat_data
             END AS data
      FROM client_stat_totals) AS totals
GROUP BY client, realm, stat_type, data
ORDER BY 1, 2, 3;

-- Whoever could read or write the totals still can.
DO $$
DECLARE
    acl RECORD;
BEGIN
    FOR acl IN
        SELECT a.privilege_type, CASE WHEN a.grantee = 0 THEN 'PUBLIC' ELSE quote_ident(r.rolname) END AS grantee
        FROM pg_class AS c
                 CROSS JOIN LATERAL aclexplode(c.relacl) AS a
                 LEFT JOIN pg_roles AS r ON r.oid = a.grantee
        WHERE c.oid = 'client_stat_totals'::regclass
          AND a.grantee <> c.relowner
    LOOP
        EXECUTE format('GRANT %s ON client_stat_totals_rounded TO %s', acl.privilege_type, acl.grantee);
    END LOOP;
END
$$;

ALTER TABLE client_stat_totals_rounded ADD CONSTRAINT pk_client_stat_totals_rounded PRIMARY KEY (client, realm, stat_key);

-- get_client_stats and the client_stats forwarding trigger name the table rather than hold on to it, so they read and
-- write the new one once it takes the name.
DROP TABLE client_stat_totals;
ALTER TABLE client_stat_totals_rounded RENAME TO client_stat_totals;
ALTER TABLE client_stat_totals RENAME CONSTRAINT pk_client_stat_totals_rounded TO pk_client_stat_totals;
ALTER TABLE client_stat_totals
    ADD CONSTRAINT fk_client_stat_totals_client FOREIGN KEY (client) REFERENCES clients (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_client_stat_totals_realm FOREIGN KEY (realm) REFERENCES realms (id);

DROP FUNCTION pg_temp.round_damage_operand(JSONB);

-- Player loads read by client, so the planner needs the new table's statistics before the first one.
ANALYZE client_stat_totals;
