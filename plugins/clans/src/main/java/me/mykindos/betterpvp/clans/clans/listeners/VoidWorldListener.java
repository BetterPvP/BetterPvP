package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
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
import me.mykindos.betterpvp.core.utilities.UtilWorld;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@CustomLog
@Singleton
public class VoidWorldListener implements Listener {

    private static final int SECONDS_BEFORE_SPAWN = 15;

    private final ClientManager clientManager;
    private final ClanManager clanManager;
    private final World voidWorld;
    private final RespawnHoldService respawnHoldService;
    private final Placement placement;
    /** How long each player in the void has gone without anything moving them on. */
    private final Map<UUID, Integer> secondsStranded = new HashMap<>();
    /** Players on their way to spawn, which takes a while when a server has to start for it. */
    private final Set<UUID> sending = ConcurrentHashMap.newKeySet();

    @Inject
    VoidWorldListener(ClientManager clientManager, ClanManager clanManager,
                      RespawnHoldService respawnHoldService, Placement placement) {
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
     * Sends players nothing else has moved on to the spawn, on a server that starts on the void. They get there when
     * the world they were in closes, or by joining without a place to be. The wait leaves time for whatever is already
     * moving them, such as a camp opening elsewhere, and a player who could not be sent is tried again after it.
     */
    @UpdateEvent(delay = 1000)
    public void sendStrandedToSpawn() {
        if (!voidWorld.equals(UtilWorld.getDefaultWorld())) {
            return;
        }

        final List<Player> stranded = voidWorld.getPlayers().stream()
                .filter(player -> !player.isOp() && !respawnHoldService.isHeld(player))
                .toList();
        secondsStranded.keySet().retainAll(stranded.stream().map(Player::getUniqueId).toList());
        for (Player player : stranded) {
            if (sending.contains(player.getUniqueId())) {
                continue;
            }
            if (secondsStranded.merge(player.getUniqueId(), 1, Integer::sum) >= SECONDS_BEFORE_SPAWN) {
                secondsStranded.remove(player.getUniqueId());
                sendToSpawn(player);
            }
        }
    }

    private void sendToSpawn(Player player) {
        sending.add(player.getUniqueId());
        placement.locate(SiteKey.of(Spawn.SITE_ID), Party.solo(player.getUniqueId()))
                .thenCompose(handle -> placement.send(player, handle))
                .whenComplete((sent, error) -> {
                    sending.remove(player.getUniqueId());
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
