package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrowSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Bat;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

/**
 * Tether Shot, on left click with a bow: where the next arrow lands, every enemy in the radius is leashed to that
 * spot. An enemy pulling past the radius is dragged back; one who breaks more than the escape distance past it is
 * hurt and slowed. The tether lets go once its duration is up.
 * <p>
 * The arrow is on the shared projectile path for prepared arrows, so Multishot, Pierce and Chain work on it; the
 * tether is {@link #landed}. A player has one tether, the last to land. It is a {@link SkillProjectile} kept by
 * {@code SkillProjectiles}, which ticks it, ends it when the ranger loses the skill, and removes it when they quit or
 * die. Its tick does what the listener's updaters, death and teleport handlers did: drop dead targets, drag, and
 * punish a break, whether by walking or teleporting. Radius, duration and damage go through the stat lookup.
 * <p>
 * It stays a {@link Listener} for one handler: the tether's invisible bats must take no damage, and a hit on a bat has
 * no ranger whose interaction it could start.
 */
@Singleton
public class TetherShotInteraction extends PreparedArrowSkillInteraction<TetherShot> implements Listener {

    static final String TETHER_BAT = "isTetherBat";

    private final Champions champions;
    private final EffectManager effects;
    private final DamageEventProcessor damage;

    @Inject
    TetherShotInteraction(TetherShot skill, SkillLevelService levels, SkillCosts costs, PreparedArrows arrows,
                          Champions champions, EffectManager effects, DamageEventProcessor damage) {
        super(skill, levels, costs, arrows);
        this.champions = champions;
        this.effects = effects;
        this.damage = damage;
    }

    /**
     * Readying it is refused while the ranger has protection.
     */
    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        final InteractionResult refused = super.beforeCosts(player, level, context);
        if (refused != null) {
            return refused;
        }
        if (effects.hasEffect(player, EffectTypes.PROTECTION)) {
            UtilMessage.message(player, "core.prefix.protection", "champions.skill.protection");
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
        return null;
    }

    /**
     * The arrow's hit does nothing; the tether is where it lands.
     */
    @Override
    protected void hit(@NotNull Player caster, @NotNull LivingEntity target, int level) {
    }

    @Override
    protected boolean reactsToLanding() {
        return true;
    }

    @Override
    protected void landed(@NotNull Player caster, int level, @NotNull Arrow arrow, @NotNull ProjectileHitEvent event) {
        final Location location = event.getHitEntity() != null ? event.getHitEntity().getLocation() : arrow.getLocation();
        caster.getWorld().playSound(arrow.getLocation(), Sound.ITEM_MACE_SMASH_AIR, 2.0F, 2.0F);
        tether(caster, location, level);
        arrow.remove();
    }

    /**
     * Leashes every enemy without protection within the radius of {@code location} to it, replacing the ranger's
     * last tether.
     */
    void tether(@NotNull Player caster, @NotNull Location location, int level) {
        for (SkillProjectile tracked : arrows.getProjectiles().<SkillProjectile>of(caster, skill)) {
            if (tracked instanceof Tether last) {
                last.discard();
            }
        }
        final Tether tether = new Tether(caster, level, skill.stat(caster, SkillStat.RADIUS, skill.getRadius(level)),
                (long) (skill.stat(caster, SkillStat.DURATION, skill.getDuration(level)) * 20));
        final List<LivingEntity> enemies = UtilEntity.getNearbyEnemies(caster, location, tether.radius);
        for (LivingEntity enemy : enemies) {
            if (effects.hasEffect(enemy, EffectTypes.PROTECTION)
                    || (enemy instanceof Bat && enemy.hasMetadata(TETHER_BAT))) {
                continue;
            }
            final Bat bat = location.getWorld().spawn(location, Bat.class, b -> {
                b.setInvisible(true);
                b.setInvulnerable(true);
                b.setAI(false);
                b.setSilent(true);
                b.setMetadata(TETHER_BAT, new FixedMetadataValue(champions, true));
            });
            UtilMessage.message(caster, skill.getClassType().getDisplayName(), "champions.skill.ranger.tether-shot.tethered",
                    Translations.keyOrText(enemy.getName()).color(NamedTextColor.YELLOW));
            UtilMessage.message(enemy, skill.getClassType().getDisplayName(), "champions.skill.ranger.tether-shot.tethered-by",
                    Component.text(caster.getName(), NamedTextColor.YELLOW));
            bat.setLeashHolder(enemy);
            tether.bats.put(enemy, bat);
        }
        if (!tether.bats.isEmpty()) {
            arrows.getProjectiles().track(caster, skill, tether);
        }
    }

    /**
     * The enemy broke the tether: the skill's damage, the slow, and the messages.
     */
    void snap(@NotNull Player caster, @NotNull LivingEntity enemy, int level) {
        damage.processDamageEvent(new DamageEvent(enemy,
                caster,
                null,
                new SkillDamageCause(skill).withBukkitCause(PROJECTILE),
                skill.stat(caster, SkillStat.DAMAGE, skill.getDamage(level)),
                "Tether"));
        effects.addEffect(enemy, caster, EffectTypes.SLOWNESS, 1, (long) (skill.getSlowDuration(level) * 1000));
        caster.getWorld().playSound(enemy.getLocation(), Sound.ITEM_ARMOR_UNEQUIP_WOLF, 1.0F, 2.0F);
        final Component name = skill.getDisplayName().color(NamedTextColor.GREEN)
                .append(Component.text(" " + level, NamedTextColor.GREEN));
        UtilMessage.message(caster, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(enemy.getName()).color(NamedTextColor.YELLOW), name);
        UtilMessage.message(enemy, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                Component.text(caster.getName(), NamedTextColor.YELLOW), name);
    }

    /** The tether's bats take no damage. */
    @EventHandler
    public void preventBatDamage(DamageEvent event) {
        if (event.getDamagee() instanceof Bat bat && bat.hasMetadata(TETHER_BAT)) {
            event.setCancelled(true);
        }
    }

    @Override
    protected void trail(@NotNull Location location) {
        new ParticleBuilder(Particle.INFESTED)
                .location(location)
                .count(1)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .spawn();
    }

    /**
     * One ranger's tether: an invisible bat per enemy, leashed to them, at the spot the arrow landed.
     */
    final class Tether implements SkillProjectile {

        private static final Particle.DustOptions RED_DUST = new Particle.DustOptions(Color.fromRGB(128, 0, 0), 1.5F);

        private final Player caster;
        private final int level;
        private final double radius;
        private final long maxTicks;
        final Map<LivingEntity, Bat> bats = new LinkedHashMap<>();
        private int ticks;

        Tether(@NotNull Player caster, int level, double radius, long maxTicks) {
            this.caster = caster;
            this.level = level;
            this.radius = radius;
            this.maxTicks = maxTicks;
        }

        @Override
        public void tick() {
            for (Bat bat : bats.values()) {
                new ParticleBuilder(Particle.DUST)
                        .location(bat.getLocation().clone().add(0, 0.4, 0))
                        .count(1)
                        .offset(0.0, 0.0, 0.0)
                        .speed(0)
                        .data(RED_DUST)
                        .receivers(60)
                        .spawn();
            }
            // The listener checked the tether every 100 ms
            if (ticks++ % 2 != 0) {
                return;
            }
            if (ticks > maxTicks) {
                for (Map.Entry<LivingEntity, Bat> entry : bats.entrySet()) {
                    caster.getWorld().playSound(entry.getKey(), Sound.ITEM_ARMOR_UNEQUIP_WOLF, 1.0F, 2.0F);
                }
                discard();
                return;
            }
            final double escape = skill.getEscapeDistance();
            final Iterator<Map.Entry<LivingEntity, Bat>> iterator = bats.entrySet().iterator();
            while (iterator.hasNext()) {
                final Map.Entry<LivingEntity, Bat> entry = iterator.next();
                final LivingEntity enemy = entry.getKey();
                final Bat bat = entry.getValue();
                if (enemy.isDead() || !enemy.isValid() || !bat.isValid()
                        || !enemy.getWorld().equals(bat.getWorld())) {
                    release(bat);
                    iterator.remove();
                    continue;
                }
                final double distance = enemy.getLocation().distance(bat.getLocation());
                if (distance > radius + escape) {
                    release(bat);
                    iterator.remove();
                    snap(caster, enemy, level);
                } else if (distance > radius) {
                    final Vector direction = bat.getLocation().toVector().subtract(enemy.getLocation().toVector()).normalize();
                    final double magnitude = Math.min(1.0, (distance - radius) / escape);
                    enemy.setVelocity(direction.multiply(magnitude));
                }
            }
        }

        @Override
        public boolean isFinished() {
            return bats.isEmpty();
        }

        @Override
        public void finish() {
            discard();
        }

        @Override
        public void discard() {
            bats.values().forEach(this::release);
            bats.clear();
        }

        private void release(@NotNull Bat bat) {
            bat.setLeashHolder(null);
            bat.remove();
        }
    }
}
