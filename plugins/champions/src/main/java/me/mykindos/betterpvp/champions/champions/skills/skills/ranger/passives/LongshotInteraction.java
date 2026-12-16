package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerShot;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Particle;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Longshot: an arrow the ranger shoots deals bonus damage if it hits someone at least the skill's distance from where
 * it was shot.
 * <p>
 * The shot is marked on the bow shot, which reaches every chain, and kept as a {@link RangerShot} with its trail; the
 * bonus is on damage dealt at {@code NORMAL}, where the listener ran, and goes through the stat lookup.
 */
@Singleton
public class LongshotInteraction extends SkillInteraction<Longshot> {

    private final SkillProjectiles projectiles;
    private final List<SkillInteraction<Longshot>> background;

    @Inject
    LongshotInteraction(Longshot skill, SkillLevelService levels, SkillCosts costs, SkillProjectiles projectiles) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.projectiles = projectiles;
        this.background = List.of(new RangerHandler<>(skill, InteractionInputs.BOW_SHOOT, levels, costs,
                (player, level, context) -> {
                    final EntityShootBowEvent event = context.getOrNull(InputMeta.BOW_SHOOT_EVENT);
                    if (event != null) {
                        shoot(player, event.getProjectile());
                    }
                }));
    }

    @Override
    public @NotNull List<SkillInteraction<Longshot>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            hit(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    /** Marks the arrow, unless something stops the skill being used. */
    void shoot(@NotNull Player player, @NotNull Entity projectile) {
        if (!(projectile instanceof Arrow arrow)
                || UtilServer.callEvent(new PlayerCanUseSkillEvent(player, skill)).isCancelled()) {
            return;
        }
        projectiles.track(player, skill, new RangerShot(arrow,
                location -> Particle.FIREWORK.builder().location(location).receivers(60).speed(0).spawn(), 4));
    }

    /** A marked arrow's hit, far enough from where it was shot, deals the bonus. */
    void hit(@NotNull Player player, int level, @NotNull DamageEvent event) {
        final RangerShot shot = RangerShot.take(projectiles, player, skill, event.getProjectile());
        if (shot == null) {
            return;
        }
        final double distance = UtilMath.offset(shot.getOrigin(), event.getDamagee().getLocation());
        if (distance >= skill.getDistance(level)) {
            event.addModifier(new SkillDamageModifier.Flat(skill, skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level))));
        }
    }
}
