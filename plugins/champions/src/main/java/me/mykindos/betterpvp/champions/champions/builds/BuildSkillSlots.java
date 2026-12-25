package me.mykindos.betterpvp.champions.champions.builds;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.Cooldown;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.statusbar.SkillSlot;
import me.mykindos.betterpvp.core.framework.statusbar.SkillSlots;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Function;

/**
 * The skill slots a player sees beside the hotbar: the active build of the class they wear.
 */
@Singleton
public class BuildSkillSlots implements Function<Player, SkillSlots> {

    // Bow is on the outside, so sword and axe are in the same place for every class.
    private static final List<SkillType> LEFT_WITH_BOW = List.of(SkillType.BOW, SkillType.SWORD, SkillType.AXE);
    private static final List<SkillType> LEFT = List.of(SkillType.SWORD, SkillType.AXE);
    private static final List<SkillType> RIGHT = List.of(SkillType.PASSIVE_A, SkillType.PASSIVE_B, SkillType.GLOBAL);

    private final RoleManager roles;
    private final BuildManager builds;
    private final CooldownManager cooldowns;
    private final SkillCharges charges;

    @Inject
    BuildSkillSlots(RoleManager roles, BuildManager builds, CooldownManager cooldowns, SkillCharges charges) {
        this.roles = roles;
        this.builds = builds;
        this.cooldowns = cooldowns;
        this.charges = charges;
    }

    @Override
    public SkillSlots apply(Player player) {
        final Role role = roles.getRole(player).orElse(null);
        if (role == null) {
            return SkillSlots.NONE;
        }
        final Optional<RoleBuild> build = builds.getObject(player.getUniqueId().toString())
                .map(own -> own.getActiveBuild(role));
        return new SkillSlots(
                slots(player, build, role.isUsesBow() ? LEFT_WITH_BOW : LEFT),
                slots(player, build, RIGHT));
    }

    private List<SkillSlot> slots(Player player, Optional<RoleBuild> build, List<SkillType> types) {
        return types.stream()
                .map(type -> build.map(own -> own.getBuildSkill(type))
                        .map(BuildSkill::getSkill)
                        .map(skill -> SkillSlot.of(type, skill.getIcon(), cooldownLeft(player, skill)))
                        .orElseGet(() -> SkillSlot.empty(type)))
                .toList();
    }

    /** The share of the skill's cooldown that is left, from 0 to 1. It is 0 while the player still has a charge. */
    private double cooldownLeft(Player player, Skill skill) {
        final OptionalDouble chargeWait = skill.getChargeWait(player);
        if (chargeWait.isPresent()) {
            return chargeWait.getAsDouble();
        }
        if (charges.hasChargeLeft(player, skill)) {
            return 0;
        }
        final Cooldown cooldown = cooldowns.getAbilityRecharge(player, skill.getName());
        // A cooldown keeps its length in milliseconds and reports what is left in seconds.
        return cooldown == null ? 0 : Math.max(0, cooldown.getRemaining() * 1000 / cooldown.getSeconds());
    }
}
