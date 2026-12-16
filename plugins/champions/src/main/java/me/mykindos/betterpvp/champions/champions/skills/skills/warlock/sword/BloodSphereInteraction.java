package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.data.BloodSphereProjectile;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Blood Sphere, on right click with a sword: send out an orb that drains the enemies it passes, then comes back and
 * heals the warlock for part of it. Right click again while it is out to call it back early.
 * <p>
 * The orb goes through the shared projectile path, one per direction of the volley, and {@link SkillProjectiles}
 * keeps it moving instead of the skill's own map and tick loop. The listener skill hid the recall in {@code canUse},
 * which ran after every gate but before the cooldown and refused the use; here it is {@link #beforeCosts}, the same
 * step. The drain goes through {@link SkillStat#DAMAGE} and its reach through {@link SkillStat#RADIUS}.
 */
@Singleton
public class BloodSphereInteraction extends ProjectileSkillInteraction<BloodSphere, BloodSphereProjectile> {

    private final DamageEventProcessor damageEventProcessor;
    private final SkillProjectiles projectiles;
    private final Champions champions;

    @Inject
    BloodSphereInteraction(BloodSphere skill, SkillLevelService levels, SkillCosts costs,
                           DamageEventProcessor damageEventProcessor, SkillProjectiles projectiles,
                           Champions champions) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.damageEventProcessor = damageEventProcessor;
        this.projectiles = projectiles;
        this.champions = champions;
    }

    /**
     * @return the player's orbs in flight, oldest first
     */
    @NotNull List<BloodSphereProjectile> spheres(@NotNull Player player) {
        return projectiles.of(player, skill);
    }

    /**
     * With an orb out, the click calls the ones still out back instead of sending another, which costs nothing.
     */
    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        final List<BloodSphereProjectile> spheres = spheres(player);
        if (spheres.isEmpty()) {
            return null;
        }
        boolean recalled = false;
        for (BloodSphereProjectile sphere : spheres) {
            if (!sphere.isImpacted()) {
                sphere.impact();
                recalled = true;
            }
        }
        if (recalled) {
            UtilMessage.message(player, skill.getName(), "champions.skill.warlock.blood-sphere.recalled", skill.getDisplayName().color(NamedTextColor.GREEN));
        }
        return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
    }

    @Override
    public @Nullable BloodSphereProjectile launch(@NotNull Player player, int level, @NotNull Vector direction,
                                                  @NotNull ProjectileModifiers modifiers) {
        final BloodSphereProjectile projectile = new BloodSphereProjectile(player,
                0.6,
                player.getEyeLocation(),
                (long) (skill.getExpireSeconds(level) * 1000d),
                skill.getGrowthPerSecond(level),
                skill.getMaxHealthPerSecond(level),
                skill.stat(player, SkillStat.DAMAGE, skill.getDamagePerSecond(level)),
                skill.stat(player, SkillStat.RADIUS, skill.getRadius(level)),
                skill.getImpactHealthMultiplier(level),
                skill.getPassiveTravelSpeed(),
                skill.getApplyTravelSpeed(),
                skill.getHealthSeconds(),
                skill.getMobHealthModifier(),
                skill, damageEventProcessor, champions, modifiers);
        projectile.redirect(direction.clone());
        projectiles.track(player, skill, projectile);
        return projectile;
    }

    /**
     * The orb drains everything in its radius; it never stops on a target.
     */
    @Override
    public boolean piercesEveryTarget() {
        return true;
    }

    @Override
    protected @NotNull InteractionResult fired(@NotNull Player player, int level, @NotNull InteractionContext context,
                                               @NotNull List<BloodSphereProjectile> launched) {
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.used", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
        return InteractionResult.Success.ADVANCE;
    }
}
