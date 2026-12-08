-- Core's V20261208_332 drops logs, logs_context and their two functions, unless Clans had yet to copy its history out
-- of logs. That copy, V20261207_2, has run by now, so whatever core left goes here. On a schema core already cleared
-- there is nothing left to drop.
DO
$$
    DECLARE
        routine REGPROCEDURE;
    BEGIN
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
