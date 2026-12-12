package me.mykindos.betterpvp.champions.champions.builds.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.ApplyBuildEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.DeleteBuildEvent;
import me.mykindos.betterpvp.champions.champions.builds.screen.SkillScreens;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.events.ClientQuitEvent;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Optional;
import java.util.UUID;

@Singleton
public class BuildListener implements Listener {

    private final Champions champions;

    private final BuildManager buildManager;

    private final SkillScreens skillScreens;

    @Inject
    BuildListener(Champions champions, BuildManager buildManager, SkillScreens skillScreens) {
        this.champions = champions;
        this.buildManager = buildManager;
        this.skillScreens = skillScreens;
    }

    @EventHandler
    public void onClientJoin(ClientJoinEvent event) {
        UtilServer.runTaskAsync(champions, () -> {
            buildManager.loadBuilds(event.getPlayer());
        });
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPlayerQuit(ClientQuitEvent event) {
        // A networked server's handoff flushes them too as it lets the player go, and whichever runs first saves them
        buildManager.flush(UUID.fromString(event.getClient().getUuid()));
        //cleanup build after a player logouts, ensuring that this is still valid during the full ClientQuitEvent
        UtilServer.runTaskLater(JavaPlugin.getPlugin(Champions.class), () -> {
            buildManager.unload(event.getClient().getUuid());
        }, 1L);
    }

    @EventHandler
    public void onOpenBuildManager(PlayerInteractEvent event) {
        if (event.getHand() == EquipmentSlot.OFF_HAND) return;
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Block block = event.getClickedBlock();
            if (block == null) return;
            if (block.getType() == Material.ENCHANTING_TABLE) {
                Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(event.getPlayer().getUniqueId().toString());
                gamerBuildsOptional.ifPresent(builds -> {
                    skillScreens.openClasses(event.getPlayer());
                    event.setCancelled(true);
                });
            }
        }
    }

    @EventHandler
    public void onDeleteBuild(DeleteBuildEvent event) {
        Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(event.getPlayer().getUniqueId().toString());
        if (gamerBuildsOptional.isPresent()) {
            buildManager.save(event.getRoleBuild());
        }
    }

    @EventHandler
    public void onApplyBuild(ApplyBuildEvent event) {
        Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(event.getPlayer().getUniqueId().toString());
        if (gamerBuildsOptional.isPresent()) {
            buildManager.activate(event.getNewBuild());
        }
    }

}
