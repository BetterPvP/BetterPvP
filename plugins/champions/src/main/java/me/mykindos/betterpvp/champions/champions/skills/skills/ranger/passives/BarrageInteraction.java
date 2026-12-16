package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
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
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Random;

import static org.bukkit.entity.AbstractArrow.PickupStatus.DISALLOWED;

/**
 * Barrage: drawing the bow charges it; the shot is followed by a volley of extra arrows, more the more it charged,
 * each dealing the skill's damage. Being in liquid loses the charge.
 * <p>
 * The charge is a {@link BowChargeInteraction}. The volley is a background interaction on the bow shot, which reaches
 * every chain, and its arrows are kept as {@link RangerShot}s; their damage is set on damage dealt at {@code LOW}, the
 * earliest there is (the listener ran at {@code LOWEST}), and goes through the stat lookup.
 */
@Singleton
public class BarrageInteraction extends BowChargeInteraction<Barrage> {

    private static final double FULL_CHARGE_VELOCITY = 3.0;

    private final Champions champions;
    private final SkillProjectiles projectiles;
    private final Random random = new Random();
    private final List<SkillInteraction<Barrage>> background;

    @Inject
    BarrageInteraction(Barrage skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                       RunningSkills running, Champions champions, SkillProjectiles projectiles) {
        super(skill, levels, costs, interrupts, running);
        this.champions = champions;
        this.projectiles = projectiles;
        this.background = List.of(
                new RangerHandler<>(skill, InteractionInputs.BOW_SHOOT, levels, costs, (player, level, context) -> {
                    final EntityShootBowEvent event = context.getOrNull(InputMeta.BOW_SHOOT_EVENT);
                    if (event != null) {
                        shoot(player, level, event.getProjectile());
                    }
                }),
                new RangerHandler<>(skill, EarlyDamageInputs.DAMAGE_DEALT_LOW, levels, costs, (player, level, context) -> {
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
    public @NotNull List<SkillInteraction<Barrage>> getBackground() {
        return background;
    }

    @Override
    protected boolean cancels(@NotNull Player player) {
        return Footing.isInLiquid(player);
    }

    /** The number of extra arrows for a charge. */
    int volley(int level, double charge) {
        return (int) (Math.pow(charge, 2) * skill.getNumArrows(level));
    }

    /** The shot is followed by the volley, one arrow a tick. */
    void shoot(@NotNull Player player, int level, @NotNull Entity projectile) {
        final ChargeData charge = running.charge(player, skill);
        if (!(projectile instanceof Arrow) || charge == null) {
            return;
        }
        final int count = volley(level, charge.getCharge());
        charge.setCharge(0);
        final double damage = skill.stat(player, SkillStat.DAMAGE, skill.getArrowDamage(level));
        final Location head = player.getLocation().add(0, player.getEyeHeight(), 0);
        final double spread = skill.getSpread();
        new BukkitRunnable() {
            int spawned = 0;

            @Override
            public void run() {
                if (spawned >= count || !player.isOnline()) {
                    this.cancel();
                    return;
                }
                final Vector direction = player.getLocation().getDirection().normalize().multiply(FULL_CHARGE_VELOCITY);
                final Location spawn = head.clone().add((random.nextDouble() - 0.5) * spread,
                        (random.nextDouble() - 0.5) * spread, (random.nextDouble() - 0.5) * spread);
                final Arrow arrow = player.getWorld().spawn(spawn, Arrow.class);
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1.0F, 1.0F);
                arrow.setShooter(player);
                arrow.setVelocity(direction);
                arrow.setDamage(damage);
                arrow.setPickupStatus(DISALLOWED);
                projectiles.track(player, skill, new RangerShot(arrow, null, 1));
                spawned++;
            }
        }.runTaskTimer(champions, 0L, 1L);
    }

    /** A volley arrow deals the skill's damage. */
    void hit(@NotNull Player player, int level, @NotNull DamageEvent event) {
        if (!(event.getProjectile() instanceof Arrow arrow)
                || RangerShot.take(projectiles, player, skill, arrow) == null) {
            return;
        }
        event.setDamage(skill.stat(player, SkillStat.DAMAGE, skill.getArrowDamage(level)));
        event.addReason(skill.getName());
    }
}
