package me.mykindos.betterpvp.clans.world.sailing;

import me.mykindos.betterpvp.core.world.site.TransitTiming;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * The destination of a voyage, and what happens when the crew arrives there.
 * <p>
 * Placing the crew is the destination's responsibility rather than the service's, because the two kinds of site behave
 * differently. A permanent site only has to choose which of its arrival points to use. An on-demand site does not exist
 * while the voyage is running, since its world is cloned on arrival, so its location cannot be resolved in advance and
 * resolving it early would hold an empty world open for the whole voyage.
 *
 * @see VoyageService for the voyage itself
 */
public interface Landfall {

    /** The display name, shown during the voyage and on arrival. */
    @NotNull Component displayName();

    /**
     * The arrival schedule for voyages to this destination.
     *
     * @param originId the site the crew departs from, or null when they are not at one
     */
    @NotNull TransitTiming timingFrom(@Nullable String originId);

    /** Called once as the crew leaves, to start whatever takes long to start before they arrive. */
    void prepare();

    /**
     * Places the crew at the destination, provisioning it first if it does not exist yet. Called once on arrival, with
     * the players still in the staging world.
     *
     * @param sailors the players still on the voyage, captain first
     * @return those who could not be placed, who are returned to their origin instead. The rest have gone ashore.
     */
    @NotNull CompletableFuture<List<Player>> setAshore(@NotNull List<Player> sailors);
}
