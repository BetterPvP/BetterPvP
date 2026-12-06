package me.mykindos.betterpvp.clans.clans.repository;

import lombok.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** One row of {@code clan_events} as a clan's log shows it, with its players and clans by name. */
@Value
public class ClanEventRecord {

    long id;
    /** The event's type, a {@link me.mykindos.betterpvp.clans.protocol.ClanEventType} name. */
    @NotNull String type;
    /** When it happened, in milliseconds since the epoch. */
    long occurred;
    @Nullable String actorName;
    @Nullable String targetName;
    @Nullable String clanName;
    @Nullable String targetClanName;
    @Nullable String rank;
    @Nullable String chunk;
    @Nullable String location;
    /** The English line of a log copied from before clan events existed, or null for an event recorded since. */
    @Nullable String message;
}
