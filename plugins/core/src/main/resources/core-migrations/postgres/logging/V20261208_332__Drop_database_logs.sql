-- Log lines go to the console, and from there to Loki, so nothing writes or reads logs, logs_context or their two
-- functions any more. Clan history was copied out of logs by Clans' V20261207_2, which runs after core's migrations,
-- so where Clans has yet to run that copy the tables are left for Clans' V20261208_332 to drop right after it.
DO
$$
    DECLARE
        routine REGPROCEDURE;
        copied  BOOLEAN;
    BEGIN
        -- Run as a string, since the history table is only there once Clans has migrated
        IF to_regclass('clans_schema_history') IS NOT NULL THEN
            EXECUTE 'SELECT EXISTS (SELECT 1 FROM clans_schema_history WHERE version = ''20261207.2'' AND success)'
                INTO copied;
            IF NOT copied THEN
                RETURN;
            END IF;
        END IF;

        FOR routine IN SELECT p.oid::REGPROCEDURE
                       FROM pg_proc p
                       WHERE p.pronamespace = current_schema()::REGNAMESPACE
                         AND p.proname IN ('get_log_messages_by_context_and_value',
                                           'get_log_messages_by_context_and_action')
            LOOP
                EXECUTE 'DROP FUNCTION ' || routine;
            END LOOP;

        DROP TABLE IF EXISTS logs_context;
        DROP TABLE IF EXISTS logs;
    END
$$;
