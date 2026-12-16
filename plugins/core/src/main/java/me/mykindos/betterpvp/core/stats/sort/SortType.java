package me.mykindos.betterpvp.core.stats.sort;

import me.mykindos.betterpvp.core.stats.Leaderboard;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * Defines parameters to sort the search of a {@link Leaderboard}
 */
public interface SortType {

    @NotNull String getName();

    /** @return What a player sees for this sort, left unresolved so it is translated for each viewer. */
    default @NotNull Component displayName() {
        return Component.text(getName());
    }

    default boolean accepts(Object entry) {
        return true;
    }
}
