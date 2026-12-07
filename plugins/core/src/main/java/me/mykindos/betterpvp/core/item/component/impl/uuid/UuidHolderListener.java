package me.mykindos.betterpvp.core.item.component.impl.uuid;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.events.ClientQuitEvent;
import me.mykindos.betterpvp.core.combat.events.KillContributionEvent;
import me.mykindos.betterpvp.core.combat.stats.model.Contribution;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Logs the unique items a player carries when they log in, log out, die or are killed. */
@Singleton
@CustomLog
public class UuidHolderListener implements Listener {

    private final ItemFactory itemFactory;
    private final ItemTrail itemTrail;
    private final UUIDController controller;
    private final UuidItemTrail trail;

    @Inject
    UuidHolderListener(ItemFactory itemFactory, ItemTrail itemTrail, UUIDController controller, UuidItemTrail trail) {
        this.itemFactory = itemFactory;
        this.itemTrail = itemTrail;
        this.controller = controller;
        this.trail = trail;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUUIDItemUserKilled(KillContributionEvent event) {
        final Player victim = event.getVictim();
        final List<UUIDController.UUIDEntry> uuidItemsList = controller.getUUIDItems(victim);
        if (uuidItemsList.isEmpty()) return;
        final Player killer = event.getKiller();
        final Map<Player, Contribution> contributions = event.getContributions();


        final String contributors = contributions.keySet().stream().map(Player::getName)
                .collect(Collectors.joining(", "));
        Location location = victim.getLocation();
        for (UUIDController.UUIDEntry entry : uuidItemsList) {
            log.info("{} was killed while holding ({}) by {} at ({}), contributed by {}",
                            victim.getName(), entry.getUuidItem().getUuid(), killer.getName(), UtilWorld.locationToString(location), contributors)
                    .setAction("ITEM_DEATH_PLAYER")
                    .addLocationContext(location)
                    .addContext("Victim", victim.getName())
                    .addContext("Killer", killer.getName())
                    .addContext("Contributors", contributors)
                    .addItemContext(itemFactory.getItemRegistry(), entry.getInstance())
                    .submit();
            itemTrail.step(ItemAction.DEATH_PLAYER, entry.getUuidItem()).by(victim).to(killer).at(location)
                    .detail(contributors).record();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUUIDItemUserDeath(PlayerDeathEvent event) {
        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        final List<UUIDController.UUIDEntry> uuidItemsList = controller.getUUIDItems(player);
        if (uuidItemsList.isEmpty()) return;
        Location location = player.getLocation();
        for (UUIDController.UUIDEntry entry : uuidItemsList) {
            log.info("{} died with ({}) at ({})", player.getName(), entry.getUuidItem().getUuid(),
                            UtilWorld.locationToString(location))
                    .setAction("ITEM_DEATH")
                    .addClientContext(player)
                    .addItemContext(itemFactory.getItemRegistry(), entry.getInstance())
                    .addLocationContext(location)
                    .submit();
            itemTrail.step(ItemAction.DEATH, entry.getUuidItem()).by(player).at(location).record();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerLogin(ClientJoinEvent event) {
        Location location = event.getPlayer().getLocation();
        controller.getUUIDItems(event.getPlayer()).forEach(entry -> {
            log.info("{} Logged in with ({}) at {}", event.getPlayer().getName(), entry.getUuidItem().getUuid(),
                            UtilWorld.locationToString(location))
                    .setAction("ITEM_LOGIN")
                    .addClientContext(event.getPlayer())
                    .addLocationContext(location)
                    .addItemContext(itemFactory.getItemRegistry(), entry.getInstance())
                    .submit();
            itemTrail.step(ItemAction.LOGIN, entry.getUuidItem()).by(event.getPlayer()).at(location).record();
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerLogout(ClientQuitEvent event) {
        trail.processExit(event.getPlayer());
    }
}
