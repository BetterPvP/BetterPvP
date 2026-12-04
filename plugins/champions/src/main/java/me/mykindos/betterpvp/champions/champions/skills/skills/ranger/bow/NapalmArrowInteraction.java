package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrowSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.FIRE;

/**
 * Napalm Arrow, on left click with a bow: the next arrow is ignited, sets whoever it hits on fire, and bursts into a
 * field of burning flames where it lands. Each flame damages and ignites the first enemy it touches.
 * <p>
 * The listener kept the arrow in a map, lit its hit from a damage handler and burst it from a
 * {@code ProjectileHitEvent} handler. Here the arrow is on the shared projectile path for prepared arrows, so Multishot,
 * Pierce and Chain work on it, and the burst is {@link #landed}. The flames are throwables that report their hits
 * here. Damage, durations and the spread of the field go through the stat lookup: the field's spread is scaled by its
 * radius stat, so Expanse and Concentrated (an area skill) change how far the flames are thrown.
 */
@Singleton
public class NapalmArrowInteraction extends PreparedArrowSkillInteraction<NapalmArrow> implements ThrowableListener {

    protected final Champions champions;
    protected final ChampionsManager manager;
    protected final DamageEventProcessor damage;
    protected final Random random = new Random();

    @Inject
    public NapalmArrowInteraction(NapalmArrow skill, SkillLevelService levels, SkillCosts costs, PreparedArrows arrows,
                                  Champions champions, ChampionsManager manager, DamageEventProcessor damage) {
        super(skill, levels, costs, arrows);
        this.champions = champions;
        this.manager = manager;
        this.damage = damage;
    }

    /**
     * Every arrow of the shot is lit.
     */
    @Override
    protected void armed(@NotNull Player player, int level, @NotNull Arrow arrow,
                         @NotNull ProjectileModifiers modifiers) {
        arrow.setFireTicks(200);
    }

    /**
     * Sets the target on fire for the burn duration, a tick after the hit, as the listener did.
     */
    @Override
    protected void hit(@NotNull Player caster, @NotNull LivingEntity target, int level) {
        final int ticks = (int) (skill.stat(caster, SkillStat.DURATION, skill.getBurnDuration(level)) * 20);
        UtilServer.runTaskLater(champions, () -> target.setFireTicks(ticks), 1);
    }

    @Override
    protected boolean reactsToLanding() {
        return true;
    }

    @Override
    protected void landed(@NotNull Player caster, int level, @NotNull Arrow arrow, @NotNull ProjectileHitEvent event) {
        final Location location = arrow.getLocation();
        caster.getWorld().playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 2.0F);
        burst(caster, location, level);
        arrow.remove();
    }

    /**
     * The field of napalm at {@code location}: the skill's flames thrown out around it.
     *
     * @return the flames thrown, in the air until they land
     */
    protected @NotNull List<Item> burst(@NotNull Player caster, @NotNull Location location, int level) {
        final double spread = spread(caster, level);
        final List<Item> flames = new ArrayList<>();
        for (int i = 0; i < skill.getNumFlames(); i++) {
            final Item flame = flame(caster, location, level);
            final double x = (random.nextDouble() - 0.5) * skill.getVelocityMultiplier() * spread;
            final double y = random.nextDouble() * skill.getYComponentVelocityMultiplier();
            final double z = (random.nextDouble() - 0.5) * skill.getVelocityMultiplier() * spread;
            flame.setVelocity(new Vector(x, y, z));
            flames.add(flame);
        }
        final List<Item> thrown = List.copyOf(flames);
        glow(location.getWorld(), flames);
        return thrown;
    }

    /**
     * @return how far the field spreads compared with the skill's own radius: 1 without area modifiers
     */
    protected double spread(@NotNull Player caster, int level) {
        final double radius = skill.getRadius(level);
        return radius <= 0 ? 1 : skill.stat(caster, SkillStat.RADIUS, radius) / radius;
    }

    /**
     * Drops one burning flame of the field at {@code location}, lasting the field's duration, without a velocity yet.
     */
    protected @NotNull Item flame(@NotNull Player caster, @NotNull Location location, int level) {
        return flame(caster, location, (long) (skill.stat(caster, SkillStat.DURATION, skill.getDuration(level)) * 1000L));
    }

    /**
     * Drops one burning flame of the field at {@code location}, lasting {@code millis}, without a velocity yet.
     */
    protected @NotNull Item flame(@NotNull Player caster, @NotNull Location location, long millis) {
        final Item fire = location.getWorld().dropItem(location, new ItemStack(Material.BLAZE_POWDER));
        final ThrowableItem throwable = new ThrowableItem(this, fire, caster, skill.getName(), millis);
        throwable.setRemoveInWater(true);
        throwable.setCanHitFriendlies(false);
        manager.getThrowables().addThrowable(throwable);
        return fire;
    }

    /**
     * Lava sparks from a random flame of the field each tick, while any is left.
     */
    protected void glow(@NotNull World world, @NotNull List<Item> flames) {
        new BukkitRunnable() {
            @Override
            public void run() {
                flames.removeIf(item -> item.isDead() || !item.isValid());
                if (flames.isEmpty()) {
                    this.cancel();
                    return;
                }
                final Item randomFire = flames.get(random.nextInt(flames.size()));
                world.spawnParticle(Particle.LAVA, randomFire.getLocation(), 0);
            }
        }.runTaskTimer(champions, 0L, 1L);
    }

    /**
     * A flame of the field touched someone: the skill's damage and the burn.
     */
    @Override
    public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
        if (hit instanceof ArmorStand || hit.equals(thrower) || !(thrower instanceof Player damager)) {
            return;
        }
        final int level = levels.getEffectiveLevel(damager, skill);
        final DamageEvent event = new DamageEvent(hit,
                damager,
                null,
                new SkillDamageCause(skill).withBukkitCause(FIRE),
                skill.stat(damager, SkillStat.DAMAGE, skill.getDamage(level)),
                skill.getName());
        event.setDamageDelay(skill.getDamageDelay());
        damage.processDamageEvent(event);
        if (!event.isCancelled()) {
            UtilEntity.setFire(hit, damager,
                    (long) skill.stat(damager, SkillStat.DURATION, skill.getBurnDuration(level)) * 1000L);
        }
    }

    @Override
    protected void trail(@NotNull Location location) {
        new ParticleBuilder(Particle.FLAME)
                .location(location)
                .count(1)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .spawn();
    }
}
