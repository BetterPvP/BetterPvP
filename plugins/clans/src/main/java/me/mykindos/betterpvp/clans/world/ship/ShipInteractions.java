package me.mykindos.betterpvp.clans.world.ship;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.sailing.MapPlace;
import me.mykindos.betterpvp.clans.world.sailing.ShipDestination;
import me.mykindos.betterpvp.clans.world.sailing.ShipDestinations;
import me.mykindos.betterpvp.clans.world.ship.crew.menu.CrewMenu;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.world.site.crew.Crew;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/** What a click on the ship's fittings does: the helm sails, and the quartermaster's book shows the crew. */
@Singleton
public class ShipInteractions {

    private final CrewService crewService;
    private final ShipDestinations destinations;
    private final ClientManager clientManager;

    @Inject
    ShipInteractions(@NotNull CrewService crewService, @NotNull ShipDestinations destinations,
                     @NotNull SceneInteractionRegistry sceneInteractions, @NotNull ClientManager clientManager) {
        this.crewService = crewService;
        this.destinations = destinations;
        this.clientManager = clientManager;

        sceneInteractions.register(ShipService.CREW_INTERACTION, (player, placement) -> openCrewBook(player));
    }

    /**
     * The wheel, which sends the crew to the place its captain chose on the map. Everyone else aboard is told whose
     * call it is.
     * <p>
     * Called straight from the {@code ship_helm} data-point rather than through an interaction name, because a wheel is
     * only ever a wheel: see {@link ShipHelms}.
     */
    public void takeTheWheel(@NotNull Player player) {
        final Optional<Crew> crew = crewService.captainedBy(player.getUniqueId());
        if (crew.isEmpty()) {
            crewService.crewOf(player.getUniqueId()).ifPresentOrElse(
                    sailing -> UtilMessage.message(player, "clans.prefix.ship", "clans.ship.not-captain"),
                    () -> UtilMessage.message(player, "clans.prefix.ship", "clans.ship.no-ship"));
            return;
        }

        if (crew.get().isSailing()) {
            UtilMessage.message(player, "clans.prefix.ship", "clans.ship.already-sailing");
            return;
        }

        final Gamer gamer = clientManager.search().online(player).getGamer();
        if (gamer.isInCombat()) {
            UtilMessage.message(player, "clans.prefix.ship", "clans.ship.in-combat");
            return;
        }

        final Optional<ShipDestination> course = destinations.courseTo(player, MapPlace.byId(crew.get().getDestination()));
        if (course.isEmpty()) {
            UtilMessage.message(player, "clans.prefix.ship", "clans.map.unreachable");
            return;
        }

        course.get().sail(crew.get());
        new SoundEffect(Sound.BLOCK_WOODEN_TRAPDOOR_OPEN, 1.2f, 0.7f).play(player);
    }

    /** The quartermaster's book — your crew if you have one, otherwise a nudge toward the navigator. */
    private void openCrewBook(@NotNull Player player) {
        final Optional<Crew> crew = crewService.crewOf(player.getUniqueId());
        if (crew.isEmpty()) {
            UtilMessage.message(player, "clans.prefix.crew", "clans.crew.not-crewed");
            return;
        }

        new CrewMenu(crewService, crew.get(), player).show(player);
    }
}
