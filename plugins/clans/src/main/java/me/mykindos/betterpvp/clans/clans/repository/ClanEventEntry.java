package me.mykindos.betterpvp.clans.clans.repository;

import lombok.Builder;
import lombok.Value;
import me.mykindos.betterpvp.clans.protocol.ClanEventType;
import me.mykindos.betterpvp.core.components.clans.IClan;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Something that happened to a clan, as one row of {@code clan_events} stores it. Names are kept as they were then, so
 * the clan's log still reads right after a clan is renamed or disbanded.
 */
@Value
@Builder
public class ClanEventEntry {

    @NotNull ClanEventType type;
    long clan;
    @Nullable String clanName;
    @Nullable UUID actor;
    @Nullable UUID targetMember;
    @Nullable Long targetClan;
    @Nullable String targetClanName;
    @Nullable String rank;
    @Nullable String chunk;
    @Nullable String location;

    /** An event of {@code clan}, done by {@code actor}, or by no player when that is null. */
    public static @NotNull ClanEventEntryBuilder of(@NotNull ClanEventType type, @NotNull IClan clan,
                                                    @Nullable UUID actor) {
        return builder().type(type).clan(clan.getId()).clanName(clan.getName()).actor(actor);
    }

    public static class ClanEventEntryBuilder {

        /** The other clan the event was with. */
        public @NotNull ClanEventEntryBuilder toward(@NotNull IClan other) {
            return targetClan(other.getId()).targetClanName(other.getName());
        }
    }
}
