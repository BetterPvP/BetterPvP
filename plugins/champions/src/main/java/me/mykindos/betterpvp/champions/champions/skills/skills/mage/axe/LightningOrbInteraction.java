package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Lightning Orb, on right click with an axe: throw an orb that bursts after the delay, or at once on the first enemy
 * it touches. Every enemy near the burst that can see it is struck by lightning, shocked, slowed and hurt.
 * <p>
 * The orb goes through the shared projectile path (CLANS-218): Multishot throws several, whose bursts hurt each enemy
 * at most once, and Chain jumps on from the first enemy a burst hurts. A burst already reaches every enemy in the
 * radius, so Pierce adds nothing ({@link #piercesEveryTarget}). Core's throwables still fly the orb; each one carries
 * the level and modifiers it was thrown with instead of the skill re-reading the level. The radius, damage and
 * durations go through the stat lookup.
 */
@Singleton
public class LightningOrbInteraction extends ProjectileSkillInteraction<LightningOrb, ThrowableItem> {

    private final EffectManager effects;
    private final DamageEventProcessor damageEventProcessor;
    private final ThrowableHandler throwables;

    @Inject
    LightningOrbInteraction(LightningOrb skill, SkillLevelService levels, SkillCosts costs, EffectManager effects,
                            DamageEventProcessor damageEventProcessor, ThrowableHandler throwables) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.effects = effects;
        this.damageEventProcessor = damageEventProcessor;
        this.throwables = throwables;
    }

    /**
     * For an override that throws the same orb and changes what happens when it would burst
     * ({@link BallLightningInteraction}).
     */
    protected LightningOrbInteraction(@NotNull LightningOrbInteraction base) {
        this(base.skill, base.levels, base.costs, base.effects, base.damageEventProcessor, base.throwables);
    }

    @Override
    public @Nullable ThrowableItem launch(@NotNull Player player, int level, @NotNull Vector direction,
                                          @NotNull ProjectileModifiers modifiers) {
        final Item orb = player.getWorld().dropItem(
                player.getEyeLocation().add(direction.clone().multiply(skill.getVelocityStrength())),
                new ItemStack(Material.DIAMOND_BLOCK));
        orb.setVelocity(direction);
        orb.setCanPlayerPickup(false);
        orb.setCanMobPickup(false);
        final ThrowableItem throwableItem = new ThrowableItem(new Orb(level, modifiers), orb, player, "Lightning Orb",
                lifetime(), false);
        throwables.addThrowable(throwableItem);
        throwableItem.getLastLocation().getWorld().playSound(throwableItem.getLastLocation(), Sound.ENTITY_SILVERFISH_HURT, 2f, 1f);
        return throwableItem;
    }

    /** @return how long, in milliseconds, an orb may live before core's throwables take it away */
    protected long lifetime() {
        return 5000;
    }

    /**
     * The orb touched an enemy or its delay ran out: it bursts and is gone. An override may hold it back first.
     */
    protected void detonate(@NotNull Player thrower, @NotNull ThrowableItem throwableItem, int level,
                            @NotNull ProjectileModifiers modifiers, @NotNull Set<UUID> hits) {
        burst(thrower, throwableItem, level, modifiers, hits);
        throwableItem.getItem().remove();
    }

    /**
     * A burst already reaches every enemy in its radius.
     */
    @Override
    public boolean piercesEveryTarget() {
        return true;
    }

    /**
     * The burst: every enemy near the orb that can see it and isn't immune to it, nor already hit by this use.
     */
    void burst(@NotNull Player thrower, @NotNull ThrowableItem throwableItem, int level,
               @NotNull ProjectileModifiers modifiers, @NotNull Set<UUID> hits) {
        final Location at = throwableItem.getItem().getLocation();
        final double radius = skill.stat(thrower, SkillStat.RADIUS, skill.getRadius(level));
        final double damage = modifiers.damage(skill.stat(thrower, SkillStat.DAMAGE, skill.getDamage(level)));
        final List<LivingEntity> struck = new ArrayList<>();
        for (LivingEntity ent : UtilEntity.getNearbyEnemies(thrower, at, radius)) {
            if (throwableItem.getImmunes().contains(ent) || !ent.hasLineOfSight(at) || !hits.add(ent.getUniqueId())) {
                continue;
            }
            strike(thrower, ent, level, damage);
            struck.add(ent);
        }
        if (!struck.isEmpty() && modifiers.chains() > 0) {
            ProjectileChain.jump(thrower, struck.getFirst(), damage, modifiers, hits,
                    (next, jumpDamage) -> strike(thrower, next, level, jumpDamage));
        }
    }

    private void strike(Player thrower, LivingEntity ent, int level, double damage) {
        effects.addEffect(ent, thrower, EffectTypes.SLOWNESS, skill.getSlowStrength(),
                (long) (skill.stat(thrower, SkillStat.DURATION, skill.getSlowDuration(level)) * 1000));
        effects.addEffect(ent, EffectTypes.SHOCK,
                (long) (skill.stat(thrower, SkillStat.DURATION, skill.getShockDuration(level)) * 1000));
        thrower.getLocation().getWorld().strikeLightning(ent.getLocation());
        damageEventProcessor.processDamageEvent(new DamageEvent(ent,
                thrower,
                null,
                new SkillDamageCause(skill).withBukkitCause(DamageCause.PROJECTILE)
                        .withCategory(DamageCauseCategory.RANGED).withCategory(DamageCauseCategory.MAGIC),
                damage,
                skill.getName()));
    }

    /** One orb in flight, with the level and modifiers it was thrown with. */
    private final class Orb implements ThrowableListener {

        private final int level;
        private final ProjectileModifiers modifiers;
        private final Set<UUID> hits;

        private Orb(int level, ProjectileModifiers modifiers) {
            this.level = level;
            this.modifiers = modifiers;
            this.hits = modifiers.hitSet();
        }

        @Override
        public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
            if (thrower instanceof Player player) {
                detonate(player, throwableItem, level, modifiers, hits);
            } else {
                throwableItem.getItem().remove();
            }
        }

        @Override
        public void onTick(ThrowableItem throwableItem) {
            if ((throwableItem.getAge() / 50) > skill.getDelay(level) * 20) {
                if (throwableItem.getThrower() instanceof Player player) {
                    detonate(player, throwableItem, level, modifiers, hits);
                } else {
                    throwableItem.getItem().remove();
                }
                return;
            }
            final Location last = throwableItem.getLastLocation();
            last.getWorld().playSound(last, Sound.BLOCK_LAVA_EXTINGUISH, 0.6f, 1.6f);
            last.getWorld().spawnParticle(Particle.FIREWORK, last, 1);
        }
    }
}
