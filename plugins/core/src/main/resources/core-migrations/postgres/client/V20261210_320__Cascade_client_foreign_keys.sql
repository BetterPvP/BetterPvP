-- Every other table keyed on a client deletes its rows with the client. These didn't, so deleting a client failed while
-- it still had an offline message, a game team or a stat total. achievement_completions had no key to clients at all.
-- A key's delete rule can't be altered in place, so each key on the column is dropped, whatever it was named, and added
-- again.
CREATE FUNCTION pg_temp.cascade_client_key(tbl TEXT, col TEXT, key_name TEXT, validate BOOLEAN) RETURNS VOID
    LANGUAGE plpgsql
AS $$
DECLARE
    old_key TEXT;
BEGIN
    IF to_regclass(tbl) IS NULL THEN
        RETURN;
    END IF;

    FOR old_key IN
        SELECT con.conname
        FROM pg_constraint AS con
                 JOIN pg_attribute AS att ON att.attrelid = con.conrelid AND att.attnum = ANY (con.conkey)
        WHERE con.conrelid = to_regclass(tbl)
          AND con.contype = 'f'
          AND con.confrelid = 'clients'::regclass
          AND att.attname = col
    LOOP
        EXECUTE format('ALTER TABLE %I DROP CONSTRAINT %I', tbl, old_key);
    END LOOP;

    EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (%I) REFERENCES clients (id) ON DELETE CASCADE%s',
                   tbl, key_name, col, CASE WHEN validate THEN '' ELSE ' NOT VALID' END);
END
$$;

-- Completions of clients deleted before there was a key: nothing can show them, and the key can't hold with them there
DELETE FROM achievement_completions AS a
WHERE NOT EXISTS (SELECT 1 FROM clients AS c WHERE c.id = a.client);

SELECT pg_temp.cascade_client_key('offline_messages', 'client', 'offline_messages_client_fkey', TRUE);
SELECT pg_temp.cascade_client_key('game_teams', 'client', 'game_teams_client_fkey', TRUE);
SELECT pg_temp.cascade_client_key('achievement_completions', 'client', 'achievement_completions_client_fkey', TRUE);

-- client_stat_totals holds millions of rows. Its key is added unchecked here and checked in V20261210_320_2, which
-- doesn't hold up writes while it scans.
SELECT pg_temp.cascade_client_key('client_stat_totals', 'client', 'fk_client_stat_totals_client', FALSE);

DROP FUNCTION pg_temp.cascade_client_key(TEXT, TEXT, TEXT, BOOLEAN);
