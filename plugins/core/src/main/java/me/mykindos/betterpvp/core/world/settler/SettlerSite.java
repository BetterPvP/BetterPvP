package me.mykindos.betterpvp.core.world.settler;

import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.core.world.settler.crew.CrewNumbers;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

/**
 * Everything settlers need from the module that owns a kind of site: where its rosters are kept, how many settlers
 * each can hold, how they look, where in its world they gather and work, and how fast its crews
 * are. Registered per site id with the {@link SettlerService}, so core never learns what the owner of a site is.
 */
public interface SettlerSite {

    /** The roster for {@code site}, or empty if its record is not loaded. */
    @NotNull Optional<Roster> roster(@NotNull SiteKey site);

    /** Called after every change to a roster, so its record can be written down. */
    void changed(@NotNull SiteKey site);

    /** How many settlers {@code site} can have in all. */
    int populationCap(@NotNull SiteKey site);

    /** How many of {@code site}'s settlers can be Workers. */
    int workerCap(@NotNull SiteKey site);

    /** Whether {@code player} may take {@code action} on the settlers of {@code site}. */
    boolean allows(@NotNull Player player, @NotNull SiteKey site, @NotNull SettlerAction action);

    @NotNull SettlerLook look(@NotNull SiteKey site, @NotNull Settler settler);

    /** Whether {@code settler} is on a job at {@code site} that is still running. */
    default boolean jobRunning(@NotNull SiteKey site, @NotNull Settler settler) {
        return false;
    }

    /** Where settlers of {@code site} appear and wander around when they have nowhere to be. */
    default @NotNull Optional<Location> home(@NotNull SiteKey site, @NotNull World world, @NotNull RegionIndex regions) {
        return Optional.empty();
    }

    /**
     * The way from {@code from} to where {@code settler} stands to work at its assignment: points to pass in order,
     * ending where it stands, facing its work. Empty if its workplace cannot be found here.
     */
    default @NotNull List<Location> wayToWork(@NotNull SiteKey site, @NotNull World world, @NotNull RegionIndex regions,
                                              @NotNull Settler settler, @NotNull Location from) {
        return List.of();
    }

    /** What happens when {@code player} right-clicks a settler. */
    default void interact(@NotNull Player player, @NotNull SiteKey site, @NotNull Settler settler) {
    }

    default @NotNull CrewNumbers crewNumbers(@NotNull SiteKey site) {
        return CrewNumbers.PLAIN;
    }

    /** What new settlers for the site are rolled from, or empty if none can be rolled for it. */
    default @NotNull Optional<SettlerTable> table(@NotNull SiteKey site) {
        return Optional.empty();
    }
}
