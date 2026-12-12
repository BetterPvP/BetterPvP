package me.mykindos.betterpvp.champions.champions.skills.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.builds.event.ChampionsBuildLoadedEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.ApplyBuildEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillDequipEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillEquipEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillUpdateEvent;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.roles.events.RoleChangeEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.events.PlayerCombatFeatureStateChangeEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Objects;
import java.util.Optional;

/** Tracks a player's skills as their build, role and combat features change, so each skill knows who has it. */
@Singleton
public class SkillLoadoutListener implements Listener {

    private final BuildManager buildManager;
    private final RoleManager roleManager;
    private final ClientManager clientManager;
    private final CombatFeaturesService combatFeaturesService;

    @Inject
    SkillLoadoutListener(BuildManager buildManager, RoleManager roleManager, ClientManager clientManager,
                         CombatFeaturesService combatFeaturesService) {
        this.buildManager = buildManager;
        this.roleManager = roleManager;
        this.clientManager = clientManager;
        this.combatFeaturesService = combatFeaturesService;
    }

    @EventHandler
    public void onSkillEquip(SkillEquipEvent event) {
        if (!combatFeaturesService.isActive(event.getPlayer())) {
            return;
        }
        final Gamer gamer = this.clientManager.search().online(event.getPlayer()).getGamer();
        event.getBuildSkill().getSkill().trackPlayer(event.getPlayer(), gamer);
    }

    @EventHandler
    public void onSkillDequip(SkillDequipEvent event) {
        final Gamer gamer = this.clientManager.search().online(event.getPlayer()).getGamer();
        event.getBuildSkill().getSkill().invalidatePlayer(event.getPlayer(), gamer);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoadBuilds(ChampionsBuildLoadedEvent event) {
        final Player player = event.getPlayer();
        if (!combatFeaturesService.isActive(player)) {
            return;
        }

        Role role = roleManager.getRole(player).orElse(null);
        if (role == null) {
            return;
        }

        GamerBuilds builds = event.getGamerBuilds();

        // Track new skills
        RoleBuild build = builds.getActiveBuild(role);
        if (build != null) {
            final Gamer gamer = this.clientManager.search().online(player).getGamer();
            build.getActiveSkills().forEach(skill -> skill.getSkill().trackPlayer(player, gamer));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onApplyBuild(ApplyBuildEvent event) {
        final Player player = event.getPlayer();
        if (!combatFeaturesService.isActive(player)) {
            return;
        }
        final Gamer gamer = this.clientManager.search().online(player).getGamer();
        event.getOldBuild().getActiveSkills().forEach(skill -> skill.getSkill().invalidatePlayer(player, gamer));
        event.getNewBuild().getActiveSkills().forEach(skill -> skill.getSkill().trackPlayer(player, gamer));
    }

    @EventHandler
    public void onRoleChange(RoleChangeEvent event) {
        if (!(event.getLivingEntity() instanceof Player player)) {
            return;
        }
        if (!combatFeaturesService.isActive(player)) {
            return;
        }
        final Role newRole = event.getRole();
        final Role previousRole = event.getPrevious();

        Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(player.getUniqueId().toString());
        if (gamerBuildsOptional.isPresent()) {
            GamerBuilds builds = gamerBuildsOptional.get();
            final Gamer gamer = this.clientManager.search().online(player).getGamer();

            // Invalidate old skills
            RoleBuild build = previousRole == null ? null : builds.getActiveBuild(previousRole);
            if (build != null) {
                build.getActiveSkills().stream().filter(Objects::nonNull).forEach(skill -> skill.getSkill().invalidatePlayer(player, gamer));
            }

            // Track with new skills
            build = newRole == null ? null : builds.getActiveBuild(newRole);
            if (build != null) {
                build.getActiveSkills().stream().filter(Objects::nonNull).forEach(skill -> skill.getSkill().trackPlayer(player, gamer));
            }
        }
    }

    @EventHandler
    public void onSkillUpdate(SkillUpdateEvent event) {
        final Gamer gamer = this.clientManager.search().online(event.getPlayer()).getGamer();
        event.getBuildSkill().getSkill().updatePlayer(event.getPlayer(), gamer);
    }

    @EventHandler
    public void onCombatFeatureStateChange(PlayerCombatFeatureStateChangeEvent event) {
        final Player player = event.getPlayer();
        final Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(player.getUniqueId().toString());
        if (gamerBuildsOptional.isEmpty()) {
            return;
        }

        final Role role = roleManager.getRole(player).orElse(null);
        if (role == null) {
            return;
        }

        final RoleBuild build = gamerBuildsOptional.get().getActiveBuild(role);
        if (build == null) {
            return;
        }

        final Gamer gamer = this.clientManager.search().online(player).getGamer();
        if (event.isActive()) {
            build.getActiveSkills().stream().filter(Objects::nonNull).forEach(skill -> skill.getSkill().trackPlayer(player, gamer));
        } else {
            build.getActiveSkills().stream().filter(Objects::nonNull).forEach(skill -> skill.getSkill().invalidatePlayer(player, gamer));
        }
    }
}
