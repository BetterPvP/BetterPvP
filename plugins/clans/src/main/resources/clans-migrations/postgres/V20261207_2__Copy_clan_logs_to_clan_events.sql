-- Copies the clan history written to core's logs before clan_events existed. Each CLAN_* log keeps its id, so copying
-- again adds nothing, and its stored English message, which the clan log shows as it was. The log's Clan, Client,
-- TargetClient and TargetClan contexts fill the columns, and a player no longer in clients is left null.
-- Core migrates before Clans, so its logs are here unless a later core migration dropped them, and then there is
-- nothing left to copy.
DO
$$
    BEGIN
        IF to_regclass('logs') IS NULL OR to_regclass('logs_context') IS NULL THEN
            RETURN;
        END IF;

        INSERT INTO clan_events (id, clan, occurred, type, actor, target_client, target_clan, data)
        SELECT l.id,
               context.clan::BIGINT,
               to_timestamp(l.log_time / 1000.0),
               substring(l.action FROM 6),
               actor.id,
               target.id,
               CASE WHEN context.target_clan ~ '^[0-9]+$' THEN context.target_clan::BIGINT END,
               jsonb_strip_nulls(jsonb_build_object('message', l.message,
                                                    'clan_name', context.clan_name,
                                                    'target_clan_name', context.target_clan_name))
        FROM logs l
                 CROSS JOIN LATERAL (
            SELECT MAX(value) FILTER (WHERE c.context = 'Clan')           AS clan,
                   MAX(value) FILTER (WHERE c.context = 'ClanName')       AS clan_name,
                   MAX(value) FILTER (WHERE c.context = 'Client')         AS client,
                   MAX(value) FILTER (WHERE c.context = 'TargetClient')   AS target_client,
                   MAX(value) FILTER (WHERE c.context = 'TargetClan')     AS target_clan,
                   MAX(value) FILTER (WHERE c.context = 'TargetClanName') AS target_clan_name
            FROM logs_context c
            WHERE c.log_id = l.id
            ) context
                 LEFT JOIN clients actor ON actor.uuid = context.client
                 LEFT JOIN clients target ON target.uuid = context.target_client
        -- Clans from before their ids were numbers cannot be found any more, so their logs stay behind
        WHERE l.action LIKE 'CLAN\_%'
          AND context.clan ~ '^[0-9]+$'
        ON CONFLICT (id) DO NOTHING;
    END
$$;
