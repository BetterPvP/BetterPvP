package me.mykindos.betterpvp.core.logging.item;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

/**
 * One row of {@code item_events}: a step in a unique item's trail.
 *
 * @param itemKey       the item's registry key, such as {@code champions:wind_blade}
 * @param player        who took the step: the holder, the storer, the buyer or the staff member
 * @param otherPlayer   who it was done to: the target of an invsee, clear or give, or the holder's killer
 * @param containerType the container or block involved, such as {@code CHEST}
 * @param detail        what the action adds: a loot source, a price, a hopper's destination or a kill's contributors
 */
public record ItemEvent(@NotNull Instant occurred,
                        int realm,
                        @NotNull UUID item,
                        @NotNull String itemKey,
                        @NotNull ItemAction action,
                        @Nullable UUID player,
                        @Nullable UUID otherPlayer,
                        @Nullable String server,
                        @Nullable String world,
                        @Nullable Integer x,
                        @Nullable Integer y,
                        @Nullable Integer z,
                        @Nullable String containerType,
                        @Nullable String detail) {
}
