-- Where each unique item has been, one row per step: stored, retrieved, dropped, picked up, bought, sold and so on.
-- It replaces the ITEM_* rows in logs and logs_context. The item's key is kept on each row, since uuiditems is gone.
-- Players are uuids, and their names are read from clients when the trail is shown. detail holds what one action
-- adds: the loot source, an auction's price, where a hopper moved the item, or who helped kill its holder.
CREATE TYPE item_action AS ENUM (
    'CONTAINER_STORE', 'RETRIEVE', 'CONTAINER_BREAK', 'CONTAINER_EXPLODE', 'PICKUP', 'INVENTORY_PICKUP',
    'INVENTORY_MOVE', 'DROP', 'DESPAWN', 'SPAWN', 'LOOT_SPAWN', 'DEATH', 'DEATH_PLAYER', 'LOGIN', 'LOGOUT',
    'INVSEE_PUT', 'INVSEE_RETRIEVE', 'BUY', 'SELL', 'CLEAR', 'BLOCK_DISPENSE',
    'AUCTION_CREATE', 'AUCTION_BUY', 'AUCTION_CANCEL');

-- One partition per month, so retention drops whole months instead of deleting rows. There is no default partition:
-- a missing month fails the insert instead of filling a catch-all, and the hourly retention job keeps two months
-- ready ahead.
CREATE TABLE item_events
(
    id              BIGINT GENERATED ALWAYS AS IDENTITY,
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
    detail          TEXT        NULL,
    PRIMARY KEY (id, occurred)
) PARTITION BY RANGE (occurred);

-- An item's trail, a player's own steps, and the steps done to a player (invsee, clear, given, killed by).
CREATE INDEX item_events_item ON item_events (item_uuid, occurred DESC);
CREATE INDEX item_events_player ON item_events (player_id, occurred DESC) WHERE player_id IS NOT NULL;
CREATE INDEX item_events_other_player ON item_events (other_player_id, occurred DESC) WHERE other_player_id IS NOT NULL;

-- This month and the next two, in UTC, named the way ItemEventRepository names them.
DO
$$
    DECLARE
        month TIMESTAMP := date_trunc('month', now() AT TIME ZONE 'UTC');
    BEGIN
        FOR i IN 0..2
            LOOP
                EXECUTE format('CREATE TABLE IF NOT EXISTS %I PARTITION OF item_events FOR VALUES FROM (%L) TO (%L)',
                               'item_events_' || to_char(month, 'YYYY_MM'),
                               month AT TIME ZONE 'UTC', (month + INTERVAL '1 month') AT TIME ZONE 'UTC');
                month := month + INTERVAL '1 month';
            END LOOP;
    END
$$;
