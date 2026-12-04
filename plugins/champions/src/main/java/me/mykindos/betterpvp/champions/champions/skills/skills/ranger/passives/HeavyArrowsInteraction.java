package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerShot;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Particle;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Heavy Arrows: drawing the bow charges it, for energy each tick, up to full. A charged shot flies faster and hits
 * harder the more it charged, and pushes the ranger back; any other shot flies slower.
 * <p>
 * The charge is a {@link BowChargeInteraction}. The shot is a background interaction on the bow shot, which reaches
 * every chain, and a charged arrow is kept as a {@link RangerShot} with its trail and charge; its bonus is one on damage
 * dealt at {@code NORMAL}, where the listener ran, and goes through the stat lookup.
 */
@Singleton
public class HeavyArrowsInteraction extends BowChargeInteraction<HeavyArrows> {

    private final EnergyService energy;
    private final SkillProjectiles projectiles;
    private final List<SkillInteraction<HeavyArrows>> background;

    @Inject
    HeavyArrowsInteraction(HeavyArrows skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                           RunningSkills running, EnergyService energy, SkillProjectiles projectiles) {
        super(skill, levels, costs, interrupts, running);
        this.energy = energy;
        this.projectiles = projectiles;
        this.background = List.of(
                new RangerHandler<>(skill, InteractionInputs.BOW_SHOOT, levels, costs, (player, level, context) -> {
                    final EntityShootBowEvent event = context.getOrNull(InputMeta.BOW_SHOOT_EVENT);
                    if (event != null) {
                        shoot(player, level, event.getProjectile());
                    }
                }),
                new RangerHandler<>(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs, (player, level, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null) {
                        hit(player, level, event);
                    }
                }));
    }

    @Override
    protected double chargePerSecond(int level) {
        return skill.getChargePerSecond(level);
    }

    @Override
    public @NotNull List<SkillInteraction<HeavyArrows>> getBackground() {
        return background;
    }

    /** A full charge holds; otherwise each tick of charge costs energy, and holds without it. */
    @Override
    protected boolean ticks(@NotNull Player player, int level, @NotNull ChargeData charge) {
        return charge.getCharge() < 1.0 && energy.use(player, skill.getName(), skill.getEnergy(player, level) / 20, false);
    }

    /** A charged arrow flies faster and pushes the ranger back; any other flies slower. */
    void shoot(@NotNull Player player, int level, @NotNull Entity projectile) {
        if (!(projectile instanceof Arrow arrow)) {
            return;
        }
        final ChargeData charge = running.charge(player, skill);
        if (charge == null || UtilServer.callEvent(new PlayerCanUseSkillEvent(player, skill)).isCancelled()) {
            arrow.setVelocity(arrow.getVelocity().multiply(skill.getArrowSpeed(level)));
            return;
        }
        final double power = charge.getCharge();
        charge.setCharge(0);
        final double velocity = (skill.getMaxArrowSpeed(level) - skill.getArrowSpeed(level)) * power + skill.getArrowSpeed(level);
        arrow.setVelocity(arrow.getVelocity().multiply(velocity));
        final RangerShot shot = new RangerShot(arrow,
                location -> Particle.ENCHANTED_HIT.builder().location(location).receivers(60).speed(0).spawn(), 1);
        shot.setValue(power);
        projectiles.track(player, skill, shot);

        final Vector pushback = player.getLocation().getDirection().multiply(-1);
        pushback.multiply(skill.getPushBack(level) * power);
        player.setVelocity(pushback);
    }

    /** A charged arrow's hit deals the bonus for its charge. */
    void hit(@NotNull Player player, int level, @NotNull DamageEvent event) {
        if (!(event.getDamagingEntity() instanceof Arrow arrow)) {
            return;
        }
        final RangerShot shot = RangerShot.take(projectiles, player, skill, arrow);
        if (shot != null) {
            event.addModifier(new SkillDamageModifier.Flat(skill,
                    skill.stat(player, SkillStat.DAMAGE, skill.getMaxDamage(level)) * shot.getValue()));
        }
    }
}
