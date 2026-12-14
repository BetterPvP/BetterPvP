package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.data.FireBlastProjectile;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.RANGED;
import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.FIRE;

/**
 * Fire Blast, on right click with an axe: a fireball that explodes a tick after it lands. Everyone in the radius it
 * can see is knocked away from it; enemies are hurt and set alight, the mage and allies are spared their next fall.
 * <p>
 * The fireball goes through the shared projectile path (CLANS-218), so Multishot fires several, the fireballs of one
 * use hurt each enemy at most once, and Chain jumps on from the first enemy the blast hurts. Its explosion already
 * reaches every enemy in the radius, so Pierce adds nothing ({@link #piercesEveryTarget}).
 * {@link SkillProjectiles} trails each fireball instead of the skill's set and updater. The listener skill's
 * {@code ProjectileHitEvent} handler is a background interaction on {@code PROJECTILE_HIT}, and the handler that
 * stops the fireball's own vanilla hit from hurting is one on damage dealt at {@code NORMAL}, where it ran. The
 * radius, damage and burn go through the stat lookup.
 */
@Singleton
public class FireBlastInteraction extends ProjectileSkillInteraction<FireBlast, FireBlastProjectile> {

    private final Champions champions;
    private final EffectManager effects;
    private final DamageEventProcessor damageEventProcessor;
    private final SkillProjectiles projectiles;
    private final List<SkillInteraction<FireBlast>> background;

    @Inject
    FireBlastInteraction(FireBlast skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                         EffectManager effects, DamageEventProcessor damageEventProcessor,
                         SkillProjectiles projectiles) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.effects = effects;
        this.damageEventProcessor = damageEventProcessor;
        this.projectiles = projectiles;
        this.background = List.of(new Impact(), new NoVanillaHit());
    }

    @Override
    public @NotNull List<SkillInteraction<FireBlast>> getBackground() {
        return background;
    }

    @Override
    public @Nullable FireBlastProjectile launch(@NotNull Player player, int level, @NotNull Vector direction,
                                                @NotNull ProjectileModifiers modifiers) {
        final LargeFireball fireball = player.launchProjectile(LargeFireball.class,
                direction.clone().multiply(skill.getSpeed()));
        fireball.setYield(0);
        fireball.setIsIncendiary(false);
        final FireBlastProjectile projectile = new FireBlastProjectile(fireball, modifiers);
        projectiles.track(player, skill, projectile);
        return projectile;
    }

    @Override
    protected @NotNull InteractionResult fired(@NotNull Player player, int level, @NotNull InteractionContext context,
                                               @NotNull List<FireBlastProjectile> launched) {
        if (!launched.isEmpty()) {
            final Location at = launched.getFirst().getFireball().getLocation();
            at.getWorld().playSound(at, Sound.ENTITY_BLAZE_SHOOT, 1.0f, 1.5f);
        }
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * The explosion already reaches every enemy in its radius.
     */
    @Override
    public boolean piercesEveryTarget() {
        return true;
    }

    /**
     * The explosion: everyone in the radius who can see it is knocked away; enemies not yet hit by this use are hurt
     * and set alight, the shooter and allies are spared their next fall. Then the use's chains jump on from the first
     * enemy hurt.
     *
     * @param hits the enemies this use has already hurt; each one hurt here is added
     */
    public void explode(@NotNull Player shooter, @NotNull Location at, int level,
                        @NotNull ProjectileModifiers modifiers, @NotNull Set<UUID> hits) {
        final double radius = skill.stat(shooter, SkillStat.RADIUS, skill.getRadius(level));
        final List<KeyValue<LivingEntity, EntityProperty>> nearby = UtilEntity.getNearbyEntities(shooter, at, radius,
                EntityProperty.ALL);

        new ParticleBuilder(Particle.EXPLOSION).location(at).count(1).receivers(60).spawn();

        if (shooter.getLocation().getWorld().equals(at.getWorld())
                && shooter.getLocation().distance(at) <= radius
                && nearby.stream().noneMatch(entry -> entry.get().equals(shooter))) {
            nearby.add(new KeyValue<>(shooter, EntityProperty.FRIENDLY));
        }

        final double damage = modifiers.damage(skill.stat(shooter, SkillStat.DAMAGE, skill.getDamage(level)));
        final double fireDuration = skill.stat(shooter, SkillStat.DURATION, skill.getFireDuration(level));
        final List<LivingEntity> hurt = new ArrayList<>();
        for (KeyValue<LivingEntity, EntityProperty> entry : nearby) {
            final EntityProperty property = entry.getValue();
            final LivingEntity target = entry.get();
            if (!target.hasLineOfSight(at)) {
                continue;
            }

            final Vector adjusted = at.toVector().add(new Vector(0, -2, 0));
            final Vector direction = target.getLocation().toVector().subtract(adjusted).normalize();
            final VelocityData velocityData = new VelocityData(direction, skill.getVelocityMultiplier(), false, 0.0D,
                    skill.getYAdd(), skill.getYMax(), skill.isGroundBoost());
            UtilVelocity.velocity(target, shooter, velocityData, VelocityType.CUSTOM);

            if (property != EntityProperty.FRIENDLY && hits.add(target.getUniqueId())) {
                burn(shooter, target, damage, fireDuration);
                hurt.add(target);
            }
            if (property == EntityProperty.FRIENDLY || target.equals(shooter)) {
                UtilServer.runTaskLater(champions, () -> effects.addEffect(target, shooter, EffectTypes.NO_FALL,
                        skill.getName(), (int) skill.getFallDamageLimit(), 50L, true, true, Footing::isGrounded), 3L);
            }
        }

        if (!hurt.isEmpty() && modifiers.chains() > 0) {
            ProjectileChain.jump(shooter, hurt.getFirst(), damage, modifiers, hits,
                    (next, jumpDamage) -> burn(shooter, next, jumpDamage, fireDuration));
        }
    }

    private void burn(Player shooter, LivingEntity target, double damage, double fireDuration) {
        damageEventProcessor.processDamageEvent(new DamageEvent(target,
                shooter,
                null,
                new SkillDamageCause(skill).withCategory(RANGED).withBukkitCause(FIRE),
                damage,
                "Fire Blast"));
        UtilServer.runTaskLater(champions, () -> UtilEntity.setFire(target, shooter, (long) (1000L * fireDuration)), 2);
    }

    /** One of the mage's fireballs landed: it explodes a tick later. */
    private final class Impact extends SkillInteraction<FireBlast> {

        private Impact() {
            super(FireBlastInteraction.this.skill, InteractionInputs.PROJECTILE_HIT,
                    FireBlastInteraction.this.levels, FireBlastInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final Projectile hit = context.getOrNull(InputMeta.PROJECTILE);
            if (!(hit instanceof LargeFireball fireball)) {
                return InteractionResult.Success.ADVANCE;
            }
            for (FireBlastProjectile projectile : projectiles.<FireBlastProjectile>of(player, skill)) {
                if (projectile.getFireball().equals(fireball)) {
                    landed(player, level, projectile);
                    break;
                }
            }
            return InteractionResult.Success.ADVANCE;
        }
    }

    void landed(@NotNull Player player, int level, @NotNull FireBlastProjectile projectile) {
        final LargeFireball fireball = projectile.getFireball();
        fireball.getWorld().playSound(fireball.getLocation(), Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 2.0f, 1.0f);
        final Location at = fireball.getLocation().add(0, 1, 0);
        UtilServer.runTaskLater(champions,
                () -> explode(player, at, level, projectile.getModifiers(), projectile.getHits()), 1L);
    }

    /** The fireball's own vanilla hit doesn't hurt: only its explosion does. */
    private final class NoVanillaHit extends SkillInteraction<FireBlast> {

        private NoVanillaHit() {
            super(FireBlastInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL,
                    FireBlastInteraction.this.levels, FireBlastInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event != null && event.getProjectile() instanceof LargeFireball) {
                event.setCancelled(true);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
