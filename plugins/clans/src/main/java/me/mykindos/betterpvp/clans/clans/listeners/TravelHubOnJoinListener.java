package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.fatigue.RespawnHoldService;
import me.mykindos.betterpvp.clans.clans.transport.TravelHub;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.Optional;

/**
 * Parks a player with no preferred spawn in the void world with the travel hub open, and reopens it if they close it.
 */
@Singleton
@CustomLog
public class TravelHubOnJoinListener implements Listener {

    private final ClientManager clientManager;
    private final TravelHub travelHub;
    private final RespawnHoldService respawnHoldService;
    private final World voidWorld;

    @Inject
    TravelHubOnJoinListener(ClientManager clientManager, RespawnHoldService respawnHoldService, TravelHub travelHub) {
        this.clientManager = clientManager;
        this.respawnHoldService = respawnHoldService;
        this.travelHub = travelHub;
        voidWorld = new BPvPWorld(BPvPWorld.VOID_WORLD_NAME).getWorld();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Client client = clientManager.search().online(player);
        Gamer gamer = client.getGamer();

        Optional<String> property = gamer.getProperty(GamerProperty.PREFERRED_SPAWN);
        if (!player.hasPlayedBefore() || property.isEmpty() || property.get().isEmpty()) {
            if (player.hasPlayedBefore()) {
                log.warn("Opening travel hub for existing player {} ({}) because preferred spawn is {}",
                        player.getName(), player.getUniqueId(), property.map(value -> value.isEmpty() ? "blank" : value).orElse("missing")).submit();
            }
            player.teleport(voidWorld.getSpawnLocation());
            player.setGameMode(GameMode.ADVENTURE);
            travelHub.menu(player, client).show(player);
        }
    }

    @UpdateEvent(delay = 500)
    public void reopenTravelHub() {
        for (Player player : voidWorld.getPlayers()) {
            if (player.isOp() || respawnHoldService.isHeld(player)) {
                continue;
            }

            if (player.getOpenInventory().getType() == InventoryType.CRAFTING) {
                travelHub.menu(player, clientManager.search().online(player)).show(player);
            }
        }
    }

}
