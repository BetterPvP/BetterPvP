package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Glacial Blade: a left click with a sword, off cooldown and with nothing right in front of the mage, throws an ice
 * shard that hurts the first enemy it hits. The listener heard the swing in a {@code PlayerInteractEvent} handler and
 * trailed its shards from a list in an updater; here the swing is the passive's left click, and each shard is its own
 * {@link ThrowableListener} that trails itself.
 * <p>
 * <b>Shared projectile path.</b> The throw goes through {@link #fire}: Multishot throws several shards, which hurt
 * each enemy once between them, Pierce lets a shard go on through enemies, and Chain jumps on from the first enemy a
 * shard hits. The damage goes through the stat lookup.
 */
@Singleton
public class GlacialBladeInteraction extends ProjectileSkillInteraction<GlacialBlade, ThrowableItem> {

    private final CooldownManager cooldowns;
    private final ThrowableHandler throwables;
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    GlacialBladeInteraction(GlacialBlade skill, SkillLevelService levels, SkillCosts costs, CooldownManager cooldowns,
                            ThrowableHandler throwables, DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.LEFT_CLICK, levels, costs);
        this.cooldowns = cooldowns;
        this.throwables = throwables;
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (!SkillWeapons.isHolding(player, SkillType.SWORD)
                || cooldowns.hasCooldown(player, skill.getName())
                || isObstructionNearby(player)) {
            return InteractionResult.Success.ADVANCE;
        }
        return super.start(player, level, context);
    }

    @Override
    protected @NotNull InteractionResult fired(@NotNull Player player, int level, @NotNull InteractionContext context,
                                               @NotNull List<ThrowableItem> launched) {
        cooldowns.use(player, skill.getName(), skill.getCooldown(player, level), false, true, skill.isCancellable());
        return InteractionResult.Success.ADVANCE;
    }

    @Override
    public @Nullable ThrowableItem launch(@NotNull Player player, int level, @NotNull Vector direction,
                                          @NotNull ProjectileModifiers modifiers) {
        final Item ice = player.getWorld().dropItem(player.getEyeLocation(), new ItemStack(Material.GHAST_TEAR));
        ice.getWorld().playSound(ice.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 2f);
        ice.setVelocity(direction.clone().multiply(2.5));
        final ThrowableItem throwable = new ThrowableItem(new Shard(level, modifiers), ice, player, skill.getName(), 5000L);
        throwables.addThrowable(throwable);
        return throwable;
    }

    static boolean isObstructionNearby(Player player) {
        final Location eyeLocation = player.getEyeLocation();
        final Vector direction = eyeLocation.getDirection();
        for (double distance = 0; distance <= 3; distance += 0.2) {
            final Location stepLocation = eyeLocation.clone().add(direction.multiply(distance));
            for (Entity entity : stepLocation.getWorld().getNearbyEntities(stepLocation, 0.2, 0.2, 0.2)) {
                if (!entity.equals(player)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A shard hit {@code hit}. */
    void hit(@NotNull Player damager, @NotNull ThrowableItem throwableItem, @NotNull Shard shard,
             @NotNull LivingEntity hit) {
        if (hit instanceof ArmorStand) {
            return;
        }
        throwableItem.getImmunes().add(hit);
        shard.caught++;
        if (shard.caught > shard.modifiers.pierces()) {
            throwableItem.getItem().remove();
        }
        if (!shard.hits.add(hit.getUniqueId())) {
            return;
        }
        final double damage = shard.modifiers.hitDamage(shard.modifiers.damage(
                skill.stat(damager, SkillStat.DAMAGE, skill.getDamage(shard.level))), shard.caught - 1);
        strike(damager, hit, damage);
        if (shard.modifiers.chains() > 0) {
            ProjectileChain.jump(damager, hit, damage, shard.modifiers, shard.hits,
                    (next, jump) -> strike(damager, next, jump));
        }
    }

    private void strike(Player damager, LivingEntity hit, double damage) {
        final DamageEvent cde = new DamageEvent(hit,
                damager,
                null,
                new SkillDamageCause(skill).withBukkitCause(DamageCause.PROJECTILE),
                damage,
                skill.getName());
        cde.setDamageDelay(0);
        damageEventProcessor.processDamageEvent(cde);
        hit.getWorld().playEffect(hit.getLocation(), Effect.DESTROY_BLOCK, Material.GLASS.createBlockData());
        damager.playSound(damager.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, SoundCategory.PLAYERS, 1.0F, 1.0F);
    }

    /** One shard in flight, with the level and modifiers it was thrown with. */
    final class Shard implements ThrowableListener {

        private final int level;
        private final ProjectileModifiers modifiers;
        private final Set<UUID> hits;
        private int caught;

        private Shard(int level, ProjectileModifiers modifiers) {
            this.level = level;
            this.modifiers = modifiers;
            this.hits = modifiers.hitSet();
        }

        @Override
        public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
            if (thrower instanceof Player player) {
                GlacialBladeInteraction.this.hit(player, throwableItem, this, hit);
            }
        }

        @Override
        public void onTick(ThrowableItem throwableItem) {
            final Item ice = throwableItem.getItem();
            if (!ice.isOnGround() && !ice.isDead() && ice.getTicksLived() < 1000) {
                ice.getWorld().spawnParticle(Particle.ITEM_SNOWBALL, ice.getLocation().add(0, 0.25, 0), 1);
            } else {
                ice.remove();
            }
        }
    }
}
