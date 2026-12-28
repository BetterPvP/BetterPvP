package me.mykindos.betterpvp.clans.world.navigation;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;
import me.mykindos.betterpvp.clans.world.model.Dock;
import me.mykindos.betterpvp.clans.world.sailing.WorldMap;
import me.mykindos.betterpvp.clans.world.ship.crew.Boarding;
import me.mykindos.betterpvp.clans.world.ship.crew.CaptainHeads;
import me.mykindos.betterpvp.clans.world.ship.crew.WaitingCrew;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The navigators on the docks. Each works one ship, and shows the crews gathering on it to their friends. */
@Singleton
public class Navigators {

    /** How close to a navigator the heads show where the map marks no dock. */
    private static final double NEAR = 16;

    private final Clans clans;
    private final ClansSceneObjectFactory objectFactory;
    private final WorldMap worldMap;
    private final Boarding boarding;
    private final ZoneManager zones;

    @Inject
    Navigators(@NotNull Clans clans, @NotNull ClansSceneObjectFactory objectFactory, @NotNull WorldMap worldMap,
               @NotNull Boarding boarding, @NotNull ZoneManager zones) {
        this.clans = clans;
        this.objectFactory = objectFactory;
        this.worldMap = worldMap;
        this.boarding = boarding;
        this.zones = zones;
    }

    /** A navigator who boards players on the ship at one berth. */
    public @NotNull SceneSpawn navigator(@NotNull Location stand, @NotNull String berthId) {
        final NavigatorNPC npc = new NavigatorNPC(objectFactory, clans, player -> worldMap.open(player, berthId),
                viewer -> heads(viewer, stand, berthId));
        return new SceneSpawn(npc, stand, objectFactory::backingEntity);
    }

    /** The captains gathering a crew at the berth that a player on the dock can join, or null when there are none. */
    @Nullable Component heads(@NotNull Player viewer, @NotNull Location stand, @NotNull String berthId) {
        final List<WaitingCrew> crews = boarding.crewsFor(viewer).stream()
                .filter(crew -> crew.isJoinable() && crew.getCrew().getBerthId().equalsIgnoreCase(berthId))
                .toList();
        if (crews.isEmpty() || !(zones.hasTagAt(viewer.getLocation(), Dock.ZONE_TAG)
                || viewer.getLocation().distanceSquared(stand) <= NEAR * NEAR)) {
            return null;
        }
        return CaptainHeads.waypoint(crews, viewer);
    }
}
