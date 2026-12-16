package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Ball Lightning (CLANS-303), the skill-specific override of Lightning Orb: where the orb would burst, on the first
 * enemy it touches or when its delay runs out, it stops and hangs in the air for {@code hover} seconds (2). Every
 * {@code pulse} seconds (0.5) it zaps each enemy within {@code radius} blocks (3, three quarters of the orb's own
 * base radius) that can see it, for {@code damage} (25%) of the orb's damage. Then it bursts as Lightning Orb does.
 * <p>
 * A zap is a small hit, not a lightning strike: no shock or slow, and it doesn't use up the burst, which still reaches
 * every enemy in its radius once. Multishot's orbs each hang and zap. The cooldown, the throw and the burst are
 * Lightning Orb's.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Lightning Orb is Lightning Orb.
 */
public class BallLightningInteraction extends LightningOrbInteraction {

    private final Plugin plugin;
    private final DamageEventProcessor damageEvents;
    @Getter
    private final double duration;
    @Getter
    private final double interval;
    @Getter
    private final double radius;
    @Getter
    private final double damageFraction;
    /** The orbs hanging in the air, so a second trigger while one hangs doesn't start it again. */
    private final Set<ThrowableItem> hanging = Collections.synchronizedSet(
            Collections.newSetFromMap(new IdentityHashMap<>()));

    @AssistedInject
    public BallLightningInteraction(@Assisted @NotNull LightningOrbInteraction lightningOrb,
                                    @NotNull Champions champions, @NotNull DamageEventProcessor damageEvents,
                                    @Assisted("duration") double duration, @Assisted("interval") double interval,
                                    @Assisted("radius") double radius,
                                    @Assisted("damageFraction") double damageFraction) {
        this(lightningOrb, (Plugin) champions, damageEvents, duration, interval, radius, damageFraction);
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull BallLightningInteraction create(@NotNull LightningOrbInteraction lightningOrb,
                                                 @Assisted("duration") double duration,
                                                 @Assisted("interval") double interval,
                                                 @Assisted("radius") double radius,
                                                 @Assisted("damageFraction") double damageFraction);
    }

    BallLightningInteraction(@NotNull LightningOrbInteraction lightningOrb, @NotNull Plugin plugin,
                             @NotNull DamageEventProcessor damageEvents, double duration, double interval,
                             double radius, double damageFraction) {
        super(lightningOrb);
        this.plugin = plugin;
        this.damageEvents = damageEvents;
        this.duration = duration;
        this.interval = interval;
        this.radius = radius;
        this.damageFraction = damageFraction;
    }

    /** The orb lives through its flight and its hang. */
    @Override
    protected long lifetime() {
        return super.lifetime() + Math.round(duration * 1000) + 1000;
    }

    @Override
    protected void detonate(@NotNull Player thrower, @NotNull ThrowableItem throwableItem, int level,
                            @NotNull ProjectileModifiers modifiers, @NotNull Set<UUID> hits) {
        if (!hanging.add(throwableItem)) {
            return; // already hanging
        }
        final Item orb = throwableItem.getItem();
        orb.setGravity(false);
        orb.setVelocity(new Vector());
        orb.getWorld().playSound(orb.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 2f);
        final long ticks = Math.max(1L, Math.round(duration * 20));
        final long every = Math.max(1L, Math.round(interval * 20));
        new BukkitRunnable() {
            long tick = 0;

            @Override
            public void run() {
                if (!orb.isValid() || !thrower.isOnline()) {
                    hanging.remove(throwableItem);
                    orb.remove();
                    cancel();
                    return;
                }
                if (tick >= ticks) {
                    hanging.remove(throwableItem);
                    cancel();
                    BallLightningInteraction.super.detonate(thrower, throwableItem, level, modifiers, hits);
                    return;
                }
                orb.setVelocity(new Vector());
                if (tick % every == 0) {
                    zap(thrower, throwableItem, level, modifiers);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    /**
     * One zap: every enemy within the radius that can see the orb and isn't immune to it takes the zap's damage.
     *
     * @return the enemies zapped
     */
    List<LivingEntity> zap(@NotNull Player thrower, @NotNull ThrowableItem throwableItem, int level,
                           @NotNull ProjectileModifiers modifiers) {
        final Location at = throwableItem.getItem().getLocation();
        final double damage = zapDamage(thrower, level, modifiers);
        final List<LivingEntity> zapped = new ArrayList<>();
        at.getWorld().playSound(at, Sound.ENTITY_BEE_STING, 1f, 0.5f);
        for (LivingEntity ent : UtilEntity.getNearbyEnemies(thrower, at, radius)) {
            if (throwableItem.getImmunes().contains(ent) || !ent.hasLineOfSight(at)) {
                continue;
            }
            arc(at, ent.getLocation().add(0, ent.getHeight() / 2, 0));
            final DamageEvent event = new DamageEvent(ent,
                    thrower,
                    null,
                    new SkillDamageCause(skill).withBukkitCause(DamageCause.CUSTOM)
                            .withCategory(DamageCauseCategory.MAGIC),
                    damage,
                    skill.getName());
            event.setDamageDelay(0);
            damageEvents.processDamageEvent(event);
            zapped.add(ent);
        }
        return zapped;
    }

    /** @return a zap's damage: its share of what the orb's burst deals the thrower's enemies */
    double zapDamage(@NotNull Player thrower, int level, @NotNull ProjectileModifiers modifiers) {
        return modifiers.damage(skill.stat(thrower, SkillStat.DAMAGE, skill.getDamage(level))) * damageFraction;
    }

    /** Sparks along the line from the orb to who it zapped. */
    private static void arc(Location from, Location to) {
        final Vector step = to.toVector().subtract(from.toVector());
        final int points = Math.max(2, (int) Math.ceil(step.length() * 3));
        step.multiply(1.0 / points);
        final Location point = from.clone();
        for (int i = 0; i <= points; i++) {
            from.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, point, 1, 0.05, 0.05, 0.05, 0);
            point.add(step);
        }
    }
}
