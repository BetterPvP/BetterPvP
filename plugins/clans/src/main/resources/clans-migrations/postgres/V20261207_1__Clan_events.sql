-- What each clan went through, one row per event: created, joined, claimed, allied and so on. The Clans service writes
-- an op's event in the same transaction as the op, and the clans plugin writes the events that change nothing stored,
-- such as invites and requests. Clans and players are bigint ids, each null when the event has none. There is no
-- foreign key to clans, since a disbanded clan's history stays readable. data holds the names at the time and the
-- rank, chunk or core location the event names, or the stored message of a row copied from the old logs.
CREATE TABLE IF NOT EXISTS clan_events
(
    id            BIGINT      NOT NULL PRIMARY KEY,
    clan          BIGINT      NOT NULL,
    occurred      TIMESTAMPTZ NOT NULL,
    type          VARCHAR(32) NOT NULL,
    actor         BIGINT      NULL,
    target_client BIGINT      NULL,
    target_clan   BIGINT      NULL,
    data          JSONB       NOT NULL DEFAULT '{}'
);

-- A clan's log, newest first. It also lists what another clan did to it, so the target side has an index of its own.
CREATE INDEX IF NOT EXISTS clan_events_clan_occurred ON clan_events (clan, occurred DESC);
CREATE INDEX IF NOT EXISTS clan_events_target_clan_occurred ON clan_events (target_clan, occurred DESC)
    WHERE target_clan IS NOT NULL;
-- The clans a player created or joined.
CREATE INDEX IF NOT EXISTS clan_events_actor_occurred ON clan_events (actor, occurred);
