-- Each matching log is read once and its context is gathered per log, so the result is sorted once on narrow rows.
-- The old version grouped every context row by the log's message, which spilled to disk for a busy player.
CREATE OR REPLACE FUNCTION get_log_messages_by_context_and_value(
    context_param VARCHAR(255),
    value_param VARCHAR(255),
    realm_param INTEGER
)
    RETURNS TABLE
            (
                message        TEXT,
                action         VARCHAR(255),
                log_time       BIGINT,
                context_values TEXT
            )
AS
$$
SELECT l.message,
       l.action,
       l.log_time,
       (SELECT STRING_AGG(CONCAT(c.context, '::', c.value), '|')
        FROM logs_context c
        WHERE c.log_id = l.id)
FROM logs l
WHERE l.id IN (SELECT m.log_id FROM logs_context m WHERE m.context = context_param AND m.value = value_param)
  AND l.realm = realm_param
ORDER BY l.log_time DESC;
$$ LANGUAGE sql STABLE;

CREATE OR REPLACE FUNCTION get_log_messages_by_context_and_action(
    context_param VARCHAR(255),
    value_param VARCHAR(255),
    action_param VARCHAR(255),
    realm_param INTEGER
)
    RETURNS TABLE
            (
                message        TEXT,
                action         VARCHAR(255),
                log_time       BIGINT,
                context_values TEXT
            )
AS
$$
SELECT l.message,
       l.action,
       l.log_time,
       (SELECT STRING_AGG(CONCAT(c.context, '::', c.value), '|')
        FROM logs_context c
        WHERE c.log_id = l.id)
FROM logs l
WHERE l.id IN (SELECT m.log_id FROM logs_context m WHERE m.context = context_param AND m.value = value_param)
  AND l.realm = realm_param
  AND l.action LIKE CONCAT(action_param, '%')
ORDER BY l.log_time DESC;
$$ LANGUAGE sql STABLE;
