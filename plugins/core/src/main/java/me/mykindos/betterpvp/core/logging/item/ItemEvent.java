package me.mykindos.betterpvp.core.logging.item;

import lombok.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

/** One row of {@code item_events}: a step in a unique item's trail. */
@Value
public class ItemEvent {

    @NotNull Instant occurred;
    int realm;
    @NotNull UUID item;
    /** The item's registry key, such as {@code champions:wind_blade}. */
    @NotNull String itemKey;
    @NotNull ItemAction action;
    /** Who took the step: the holder, the storer, the buyer or the staff member. */
    @Nullable UUID player;
    /** Who it was done to: the target of an invsee, clear or give, or the holder's killer. */
    @Nullable UUID otherPlayer;
    @Nullable String server;
    @Nullable String world;
    @Nullable Integer x;
    @Nullable Integer y;
    @Nullable Integer z;
    /** The container or block involved, such as {@code CHEST}. */
    @Nullable String containerType;
    /** What the action adds: a loot source, a price, a hopper's destination or a kill's contributors. */
    @Nullable String detail;
}
