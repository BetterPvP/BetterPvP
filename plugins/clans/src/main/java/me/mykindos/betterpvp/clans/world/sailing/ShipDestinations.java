package me.mykindos.betterpvp.clans.world.sailing;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.Site;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.SiteOwners;
import me.mykindos.betterpvp.core.world.site.SiteRegistry;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Turns a place on the world map into a course a ship can set. A place that is one site leads there, the camp to the
 * player's own, and a tier to an island of that tier the game picks.
 */
@Singleton
public class ShipDestinations {

    private final SiteRegistry registry;
    private final SiteInstances instances;
    private final CampStore camps;
    private final VoyageService voyageService;
    private final Placement placement;
    private final SiteOwners owners;

    @Inject
    ShipDestinations(@NotNull SiteRegistry registry, @NotNull SiteInstances instances,
                     @NotNull CampStore camps, @NotNull VoyageService voyageService,
                     @NotNull Placement placement, @NotNull SiteOwners owners) {
        this.registry = registry;
        this.instances = instances;
        this.camps = camps;
        this.voyageService = voyageService;
        this.placement = placement;
        this.owners = owners;
    }

    /** The course to a place, or empty when the player is there already, clouds cover it or no ship can reach it now. */
    public @NotNull Optional<ShipDestination> courseTo(@NotNull Player player, @NotNull MapPlace place) {
        return isClouded(player, place) ? Optional.empty() : staffCourseTo(player, place);
    }

    /** As {@link #courseTo}, clouds or not. */
    public @NotNull Optional<ShipDestination> staffCourseTo(@NotNull Player player, @NotNull MapPlace place) {
        if (standingOn(player).filter(place::equals).isPresent()) {
            return Optional.empty();
        }
        if (place.getTier() > 0) {
            return island(place);
        }
        return registry.get(place.getSiteId()).flatMap(site -> owners.keyFor(site, player)
                // The map names the camps as a group, but a crew sails to one
                .map(key -> destination(site, key, place == MapPlace.CAMP ? site.getDisplayName() : place.displayName()))
                .filter(ShipDestination::isReady));
    }

    /** The place the player's world belongs to, if the map shows it. */
    public @NotNull Optional<MapPlace> standingOn(@NotNull Player player) {
        return siteOf(player).flatMap(MapPlace::ofSite);
    }

    /** The id of the site the player's world belongs to, resource islands included. */
    public @NotNull Optional<String> siteOf(@NotNull Player player) {
        return instances.byWorld(player.getWorld().getName()).map(instance -> instance.getKey().getSiteId());
    }

    /** The camp of the player's clan, or empty for a player without one. */
    public @NotNull Optional<SiteKey> campOf(@NotNull Player player) {
        return registry.get(Camps.SITE_ID).flatMap(site -> owners.keyFor(site, player));
    }

    /** Whether clouds keep the player from a place, which they do until their clan has a Watchtower. */
    public boolean isClouded(@NotNull Player player, @NotNull MapPlace place) {
        return place.isClouded() && !hasWatchtower(player);
    }

    /** Whether the player's clan has a Watchtower, as far as this server has read. */
    public boolean hasWatchtower(@NotNull Player player) {
        return campOf(player)
                .flatMap(camp -> camps.cached(camp.getOwnerId()))
                .filter(camp -> camp.getHolding().hasBuilt(CampStructures.WATCHTOWER))
                .isPresent();
    }

    private @NotNull Optional<ShipDestination> island(@NotNull MapPlace tier) {
        final List<ShipDestination> islands = registry.all().stream()
                .filter(site -> site.getTiers().contains(tier.getTier()) && hasRoom(site))
                .map(site -> destination(site, site.key(), tier.displayName()))
                .filter(ShipDestination::isReady)
                .toList();
        return islands.isEmpty() ? Optional.empty()
                : Optional.of(islands.get(ThreadLocalRandom.current().nextInt(islands.size())));
    }

    /** Whether the site may still open another instance, so the map never sets a course that would be refused. */
    private boolean hasRoom(@NotNull Site site) {
        final int max = site.getPolicy().getMax();
        return max <= 0 || instances.forKey(site.key()).size() < max;
    }

    private @NotNull ShipDestination destination(@NotNull Site site, @NotNull SiteKey key,
                                                 @NotNull Component displayName) {
        return new ShipDestination(site, key, displayName, voyageService, placement);
    }
}
