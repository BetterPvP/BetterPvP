package me.mykindos.betterpvp.champions.champions.skills.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.core.combat.click.events.RightClickEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/**
 * What a click with a skill weapon does besides starting a skill: the shield a running skill blocks with, and the
 * clicks on doors and sponges that should not use the held item. Clicks and drops start skills on core's interaction
 * system ({@code SkillInteraction}, CLANS-228), which also skips the click right after opening a door.
 */
@Singleton
public class SkillActivationListener implements Listener {

    private final BuildManager buildManager;
    private final RoleManager roleManager;
    private final CooldownManager cooldownManager;
    private final RunningSkills runningSkills;

    @Inject
    SkillActivationListener(BuildManager buildManager, RoleManager roleManager, CooldownManager cooldownManager,
                            RunningSkills runningSkills) {
        this.buildManager = buildManager;
        this.roleManager = roleManager;
        this.cooldownManager = cooldownManager;
        this.runningSkills = runningSkills;
    }

    /** Shows the shield of the skill in the held weapon's slot, as it asks while running or ready. */
    @EventHandler
    public void onRightClick(RightClickEvent event) {
        Player player = event.getPlayer();
        ItemStack mainHand = player.getInventory().getItemInMainHand();

        SkillType skillType = SkillWeapons.getTypeFrom(mainHand);
        if (skillType == null) {
            return;
        }

        Role role = roleManager.getRole(player).orElse(null);
        if (role == null) return;

        Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(player.getUniqueId().toString());
        if (gamerBuildsOptional.isEmpty()) {
            return;
        }

        RoleBuild build = gamerBuildsOptional.get().getActiveBuild(role);
        if (build == null) return;

        final BuildSkill inSlot = build.getBuildSkill(skillType);
        if (inSlot != null && inSlot.getSkill() != null) {
            final ItemStack blocking = runningSkills.blockingItem(player, inSlot.getSkill());
            if (blocking != null) {
                event.setBlockingItem(blocking);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onRightClickCancellations(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick()) return;

        Player player = event.getPlayer();

        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Block block = event.getClickedBlock();
            if (block != null) {
                if (block.getType().name().contains("SPONGE")) {
                    // Only cancel if the sponge is below the player
                    if (block.getLocation().getY() < player.getLocation().getY()) {
                        event.setUseItemInHand(Event.Result.DENY);
                        return;
                    }
                } else if (block.getType().name().contains("DOOR")) {
                    cooldownManager.use(event.getPlayer(), "DoorAccess", 0.01, false);
                    event.setUseItemInHand(Event.Result.DENY);
                    return;
                }
            }
        }

    }
}
