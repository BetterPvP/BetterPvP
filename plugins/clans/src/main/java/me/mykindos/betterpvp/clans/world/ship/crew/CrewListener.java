package me.mykindos.betterpvp.clans.world.ship.crew;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Keeps crew membership in step with who is actually standing on the ship.
 * <p>
 * Walking off <em>is</em> the gesture for leaving a crew, so there is no command for it. That only holds while a crew
 * is at the dock: once it sails the roster is fixed, and stepping off the deck in mid-ocean means nothing.
 */
@Singleton
public class CrewListener implements Listener {

    private final CrewService crewService;
    private final ShipService shipService;
    private final Boarding boarding;

    @Inject
    CrewListener(@NotNull CrewService crewService, @NotNull ShipService shipService, @NotNull Boarding boarding) {
        this.crewService = crewService;
        this.shipService = shipService;
        this.boarding = boarding;
    }

    /**
     * Leaving the hull leaves the crew.
     * <p>
     * Gated on actually changing block, because this runs for every movement packet and a hull test on each one would
     * be paid by every player on the server.
     */
    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }

        final Player player = event.getPlayer();
        crewService.crewOf(player.getUniqueId())
                .filter(crew -> shipService.berthAt(event.getTo())
                        .filter(berth -> berth.getId().equals(crew.getBerthId())).isEmpty())
                .ifPresent(crew -> boarding.leave(player));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        boarding.leave(event.getPlayer());
        // Somebody who quits at sea leaves too
        crewService.leave(event.getPlayer().getUniqueId());
    }
}
