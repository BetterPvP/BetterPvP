-- V20260511_1 sat outside postgres/, so it never ran. Production got the key by hand, so add it only where it's missing
-- or covers other columns.
DO $$
DECLARE
    current_key TEXT;
    key_columns TEXT[];
BEGIN
    SELECT con.conname, array_agg(att.attname::TEXT ORDER BY cols.ordinality)
    INTO current_key, key_columns
    FROM pg_constraint AS con
             CROSS JOIN LATERAL unnest(con.conkey) WITH ORDINALITY AS cols(attnum, ordinality)
             JOIN pg_attribute AS att ON att.attrelid = con.conrelid AND att.attnum = cols.attnum
    WHERE con.conrelid = 'champions_combat_stats'::regclass
      AND con.contype = 'p'
    GROUP BY con.conname;

    IF key_columns = ARRAY ['client', 'realm', 'class'] THEN
        RETURN;
    END IF;

    IF current_key IS NOT NULL THEN
        EXECUTE format('ALTER TABLE champions_combat_stats DROP CONSTRAINT %I', current_key);
    END IF;

    -- Without the key nothing stopped a NULL class or a second row for the same client, realm and class
    UPDATE champions_combat_stats SET class = '' WHERE class IS NULL;
    DELETE FROM champions_combat_stats AS a
        USING champions_combat_stats AS b
    WHERE a.client = b.client
      AND a.realm = b.realm
      AND a.class = b.class
      AND a.ctid < b.ctid;

    ALTER TABLE champions_combat_stats ADD CONSTRAINT champions_combat_stats_pk PRIMARY KEY (client, realm, class);
END
$$;
