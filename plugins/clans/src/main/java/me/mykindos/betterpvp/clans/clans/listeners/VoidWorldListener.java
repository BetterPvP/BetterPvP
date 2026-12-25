package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.fatigue.RespawnHoldService;
import me.mykindos.betterpvp.clans.world.spawn.Spawn;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import me.mykindos.betterpvp.core.world.site.Party;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.Optional;

@CustomLog
@Singleton
public class VoidWorldListener implements Listener {

    private final Clans clans;
    private final ClientManager clientManager;
    private final ClanManager clanManager;
    private final World voidWorld;
    private final RespawnHoldService respawnHoldService;
    private final Placement placement;

    @Inject
    VoidWorldListener(Clans clans, ClientManager clientManager, ClanManager clanManager,
                      RespawnHoldService respawnHoldService, Placement placement) {
        this.clans = clans;
        this.clientManager = clientManager;
        this.clanManager = clanManager;
        this.respawnHoldService = respawnHoldService;
        this.placement = placement;
        voidWorld = new BPvPWorld(BPvPWorld.VOID_WORLD_NAME).getWorld();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(DamageEvent event) {
        if (event.getDamagee().getWorld().getName().equals(BPvPWorld.VOID_WORLD_NAME)) {
            event.cancel("Cannot take damage in void world");
        }
    }

    @UpdateEvent(delay = 500)
    public void keepPlayersInAdventure() {
        for (Player player : voidWorld.getPlayers()) {
            if (!player.isOp()) {
                if (respawnHoldService.isHeld(player)) {
                    continue;
                }

                if (player.getGameMode() != GameMode.ADVENTURE) {
                    player.setGameMode(GameMode.ADVENTURE);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Client client = clientManager.search().online(player);
        Gamer gamer = client.getGamer();

        Optional<String> property = gamer.getProperty(GamerProperty.PREFERRED_SPAWN);
        if (property.isEmpty() || property.get().isEmpty()) {
            return;
        }

        Optional<Clan> preferredSpawnOptional = clanManager.getClanByName(property.get());
        if (preferredSpawnOptional.isEmpty()) {
            return;
        }

        Clan clan = preferredSpawnOptional.get();
        if (clan.getCore() == null || clan.getCore().getPosition() == null) {
            return;
        }

        event.setRespawnLocation(clan.getCore().getPosition());
    }

    /**
     * Sends a player put in the void on to the spawn, as when the world they were in closed on a server that starts on
     * the void. A second goes by first, so a player already leaving this server isn't sent twice.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (isLeftInVoid(event.getPlayer(), event.getTo().getWorld())) {
            UtilServer.runTaskLater(clans, () -> sendToSpawn(event.getPlayer()), 20L);
        }
    }

    private boolean isLeftInVoid(Player player, World world) {
        return world.getName().equals(BPvPWorld.VOID_WORLD_NAME) && !player.isOp() && !respawnHoldService.isHeld(player);
    }

    private void sendToSpawn(Player player) {
        if (!player.isOnline() || !isLeftInVoid(player, player.getWorld())) {
            return;
        }

        placement.locate(SiteKey.of(Spawn.SITE_ID), Party.solo(player.getUniqueId()))
                .thenCompose(handle -> placement.send(player, handle))
                .whenComplete((sent, error) -> {
                    if (!Boolean.TRUE.equals(sent)) {
                        log.warn("Could not send {} from the void to spawn", player.getName(), error).submit();
                    }
                });
    }

    @EventHandler (priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if(player.getWorld().getName().equals(BPvPWorld.VOID_WORLD_NAME)) {
            if(!player.isOp()) {
                event.setCancelled(true);
            }
        }
    }

}
