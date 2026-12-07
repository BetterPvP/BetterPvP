-- item_events is kept for good, to trace one item back through everyone who held it, so it no longer needs a
-- partition per month: no month is ever dropped, and looking an item or a player up would search every month.
-- The steps already stored are copied across with their ids.
CREATE TEMPORARY TABLE item_events_copy ON COMMIT DROP AS SELECT * FROM item_events;

DROP TABLE item_events;

CREATE TABLE item_events
(
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred        TIMESTAMPTZ NOT NULL,
    realm           INTEGER     NOT NULL,
    item_uuid       UUID        NOT NULL,
    item_key        TEXT        NOT NULL,
    action          item_action NOT NULL,
    player_id       UUID        NULL,
    other_player_id UUID        NULL,
    server          TEXT        NULL,
    world           TEXT        NULL,
    x               INTEGER     NULL,
    y               INTEGER     NULL,
    z               INTEGER     NULL,
    container_type  TEXT        NULL,
    detail          TEXT        NULL
);

INSERT INTO item_events (id, occurred, realm, item_uuid, item_key, action, player_id, other_player_id, server, world,
                         x, y, z, container_type, detail)
    OVERRIDING SYSTEM VALUE
SELECT id, occurred, realm, item_uuid, item_key, action, player_id, other_player_id, server, world,
       x, y, z, container_type, detail
FROM item_events_copy;

SELECT setval(pg_get_serial_sequence('item_events', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM item_events;

-- An item's trail, a player's own steps, and the steps done to a player (invsee, clear, given, killed by).
CREATE INDEX item_events_item ON item_events (item_uuid, occurred DESC);
CREATE INDEX item_events_player ON item_events (player_id, occurred DESC) WHERE player_id IS NOT NULL;
CREATE INDEX item_events_other_player ON item_events (other_player_id, occurred DESC) WHERE other_player_id IS NOT NULL;
