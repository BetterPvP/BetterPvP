package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrowSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.location.Geometry;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Storm Sphere, on left click with a bow: the next arrow strikes whoever it hits with lightning, and leaves a sphere
 * where it lands that shocks and silences every enemy inside it with a line of sight to its centre, at once and then
 * each second, for the skill's duration.
 * <p>
 * The arrow is on the shared projectile path for prepared arrows, so Multishot, Pierce and Chain work on it; the
 * sphere is {@link #landed}. A player has one sphere, the last one to land, kept in the actor scope; its pulse is a
 * background interaction on the tick input that runs every 100 ms, as the listener's updater did. Radius and duration
 * go through the stat lookup.
 * <p>
 * It stays a {@link Listener} for one handler: the lightning it strikes must not set anyone on fire, and a
 * lightning strike's {@code EntityCombustByEntityEvent} has no player input to start an interaction from.
 */
@Singleton
public class StormSphereInteraction extends PreparedArrowSkillInteraction<StormSphere> implements Listener {

    /** The player's sphere, while it lasts. */
    static final ActorKey<Sphere> SPHERE = ActorKey.keptOnDeath("storm-sphere:sphere");

    private static final String LIGHTNING = "StormSphere";

    private final Champions champions;
    private final EffectManager effects;
    private final ActorStateStore state;
    private final List<SkillInteraction<StormSphere>> background;

    @Inject
    StormSphereInteraction(StormSphere skill, SkillLevelService levels, SkillCosts costs, PreparedArrows arrows,
                           Champions champions, EffectManager effects, ActorStateStore state) {
        super(skill, levels, costs, arrows);
        this.champions = champions;
        this.effects = effects;
        this.state = state;
        final List<SkillInteraction<StormSphere>> all = new ArrayList<>(super.getBackground());
        all.add(new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs, (player, level, context) -> {
            if (Bukkit.getCurrentTick() % 2 == 0) {
                pulse(player, level, System.currentTimeMillis());
            }
        }));
        this.background = List.copyOf(all);
    }

    @Override
    public @NotNull List<SkillInteraction<StormSphere>> getBackground() {
        return background;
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

    @Override
    protected void hit(@NotNull Player caster, @NotNull LivingEntity target, int level) {
        final LightningStrike lightning = target.getWorld().strikeLightning(target.getLocation());
        lightning.setMetadata(LIGHTNING, new FixedMetadataValue(champions, true));
    }

    @Override
    protected boolean reactsToLanding() {
        return true;
    }

    @Override
    protected void landed(@NotNull Player caster, int level, @NotNull Arrow arrow, @NotNull ProjectileHitEvent event) {
        final Location location = arrow.getLocation();
        final long now = System.currentTimeMillis();
        sphere(caster, location, skill.stat(caster, SkillStat.RADIUS, skill.getRadius(level)));
        caster.getWorld().playSound(location, Sound.ENTITY_ELDER_GUARDIAN_AMBIENT_LAND, 0.5F, 2.0F);
        state.set(caster.getUniqueId(), SPHERE, new Sphere(now, now, location));
        burst(caster, location, skill.stat(caster, SkillStat.RADIUS, skill.getRadius(level)), level);
    }

    /**
     * Each second while the player's sphere lasts: its outline, and a burst on everyone in it. The sphere is gone
     * once its duration has run out.
     */
    void pulse(@NotNull Player player, int level, long now) {
        final Sphere sphere = state.get(player.getUniqueId(), SPHERE).orElse(null);
        if (sphere == null) {
            return;
        }
        if (now - sphere.timestamp() >= (long) skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000L) {
            state.remove(player.getUniqueId(), SPHERE);
            return;
        }
        if (!UtilTime.elapsed(sphere.lastPulse(), 1000L)) {
            return;
        }
        state.set(player.getUniqueId(), SPHERE, new Sphere(sphere.timestamp(), now, sphere.location()));
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        sphere(player, sphere.location(), radius);
        burst(player, sphere.location(), radius, level);
    }

    /** Shocks and silences every enemy in the sphere who can see its centre, unless they have protection. */
    private void burst(@NotNull Player caster, @NotNull Location location, double radius, int level) {
        final double burst = skill.getBurstDuration(level);
        for (LivingEntity target : UtilEntity.getNearbyEnemies(caster, location, radius)) {
            if (target.hasLineOfSight(location) && !effects.hasEffect(target, EffectTypes.PROTECTION)) {
                effects.addEffect(target, caster, EffectTypes.SHOCK, (long) burst * (1000L / 10L));
                effects.addEffect(target, caster, EffectTypes.SILENCE, (long) burst * 1000L);
            }
        }
    }

    private void sphere(@NotNull Player caster, @NotNull Location center, double radius) {
        for (Location point : Geometry.getSphere(center, radius, 25)) {
            final Color color = UtilMath.randDouble(0.0, 1.0) > 0.5 ? Color.TEAL : Color.BLUE;
            final Color toColor = UtilMath.randDouble(0.0, 1.0) > 0.5 ? Color.BLUE : Color.AQUA;
            new ParticleBuilder(Particle.DUST_COLOR_TRANSITION)
                    .location(point)
                    .count(1)
                    .speed(1)
                    .data(new Particle.DustTransition(color, toColor, 1.5f))
                    .source(caster)
                    .receivers(60)
                    .spawn();
        }
    }

    /** The skill's lightning sets no one on fire. */
    @EventHandler
    public void onEntityCombustByEntity(EntityCombustByEntityEvent event) {
        if (event.getCombuster() instanceof LightningStrike lightning && lightning.hasMetadata(LIGHTNING)) {
            event.setCancelled(true);
        }
    }

    @Override
    protected void trail(@NotNull Location location) {
        new ParticleBuilder(Particle.DRIPPING_WATER)
                .location(location)
                .count(1)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .spawn();
    }

    /**
     * A sphere: when it landed, when it last pulsed, and where.
     */
    record Sphere(long timestamp, long lastPulse, @NotNull Location location) {
    }
}
