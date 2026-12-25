package me.mykindos.betterpvp.clans.display;

import lombok.Value;
import me.mykindos.betterpvp.clans.clans.ClanRelation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Everything the top of the screen shows. Two equal views look the same.
 */
@Value
class ClanHudView {

    /** The name of the land the player stands on, in their language. */
    String territory;
    /** The relation of its owner to the player, or null on nobody's land. */
    @Nullable ClanRelation relation;
    List<Mate> mates;

    /** A clanmate in the panel. */
    @Value
    static class Mate {
        UUID id;
        String name;
        /** How much of their health bar is filled, in pixels. */
        int health;
    }
}
