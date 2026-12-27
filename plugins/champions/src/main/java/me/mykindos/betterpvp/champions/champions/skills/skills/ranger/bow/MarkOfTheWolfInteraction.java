package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrow;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrowSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Mark Of The Wolf, on left click with a bow: the next arrow marks whoever it hits for the skill's duration. A marked
 * enemy is darkened and glows for the ranger and their allies nearby; a marked ally gets speed, and their next melee
 * hit deals extra damage. A ranger marks themself by catching their own arrow, shot weakly upwards, on its way down.
 * <p>
 * The arrow is on the shared projectile path for prepared arrows, so Multishot, Pierce and Chain mark more targets.
 * The ranger's marks are kept in their actor scope, and a marked player's mark in theirs, so both are dropped when
 * they quit or die. A background interaction on the tick input expires the marks, shows a marked ally's particles,
 * and catches the upward arrow, as the listener's updaters did. Duration and extra damage go through the stat lookup.
 * <p>
 * It stays a {@link Listener} for one handler: the extra damage is on a marked ally's melee hit, and that ally need
 * not have the skill, so the hit does not reach this skill's chains.
 */
@Singleton
public class MarkOfTheWolfInteraction extends PreparedArrowSkillInteraction<MarkOfTheWolf> implements Listener {

    /** The targets the ranger has marked, and when. */
    static final ActorKey<Map<LivingEntity, Long>> MARKS = ActorKey.keptOnDeath("mark-of-the-wolf:marks");

    /** The ranger who marked this player. */
    static final ActorKey<UUID> MARKED_BY = ActorKey.of("mark-of-the-wolf:marked-by");

    /** An arrow shot weakly enough upwards that the ranger can catch it to mark themself. */
    static final String UPWARD = "bpvp_mark_of_the_wolf_upward";

    private final EffectManager effects;
    private final ActorStateStore state;
    private final List<SkillInteraction<MarkOfTheWolf>> background;

    @Inject
    MarkOfTheWolfInteraction(MarkOfTheWolf skill, SkillLevelService levels, SkillCosts costs, PreparedArrows arrows,
                             EffectManager effects, ActorStateStore state) {
        super(skill, levels, costs, arrows);
        this.effects = effects;
        this.state = state;
        final List<SkillInteraction<MarkOfTheWolf>> all = new ArrayList<>(super.getBackground());
        all.add(new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs, (player, level, context) -> {
            expire(player, level, System.currentTimeMillis());
            catchUpward(player, level);
        }));
        this.background = List.copyOf(all);
    }

    @Override
    public @NotNull List<SkillInteraction<MarkOfTheWolf>> getBackground() {
        return background;
    }

    @Override
    protected void armed(@NotNull Player player, int level, @NotNull Arrow arrow,
                         @NotNull ProjectileModifiers modifiers) {
        final Vector velocity = arrow.getVelocity();
        final double length = velocity.length();
        if (length > 0 && length < 0.5 && velocity.getY() / length >= 0.5) {
            arrow.addScoreboardTag(UPWARD);
        }
    }

    @Override
    protected void hit(@NotNull Player caster, @NotNull LivingEntity target, int level) {
        mark(caster, target, level);
    }

    /**
     * Marks {@code target}: an enemy is darkened and glows for the ranger and their allies, an ally (or the ranger)
     * gets speed.
     */
    void mark(@NotNull Player caster, @NotNull LivingEntity target, int level) {
        final Map<LivingEntity, Long> marks = state.get(caster.getUniqueId(), MARKS).orElseGet(WeakHashMap::new);
        marks.put(target, System.currentTimeMillis());
        state.set(caster.getUniqueId(), MARKS, marks);
        state.set(target.getUniqueId(), MARKED_BY, caster.getUniqueId());
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_WOLF_GROWL, 0.5f, 2.0f);

        final long duration = (long) (duration(caster, level) * 1000L);
        if (!UtilEntity.isEntityFriendly(caster, target)) {
            effects.addEffect(target, caster, EffectTypes.DARKNESS, 1, duration);
            glow(caster, UtilPlayer.getNearbyAllies(caster, caster.getLocation(), 45.0), target, true);
        } else {
            effects.addEffect(target, caster, EffectTypes.SPEED, skill.getSpeedStrength(level), duration);
        }

        final Component name = name(level);
        UtilMessage.message(caster, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(target.getName()).color(NamedTextColor.YELLOW), name);
        if (!caster.equals(target) && target instanceof Player targetPlayer) {
            UtilMessage.message(targetPlayer, skill.getClassType().getDisplayName(), "champions.skill.hit-by-alt",
                    Component.text(caster.getName(), NamedTextColor.YELLOW), name);
        }
    }

    /**
     * Ends the ranger's marks that ran out (an enemy stops glowing) or whose target is gone; a marked ally shows
     * the mark's particles while it lasts.
     */
    void expire(@NotNull Player caster, int level, long now) {
        final Map<LivingEntity, Long> marks = state.get(caster.getUniqueId(), MARKS).orElse(null);
        if (marks == null) {
            return;
        }
        final long duration = (long) (duration(caster, level) * 1000);
        final Iterator<Map.Entry<LivingEntity, Long>> iterator = marks.entrySet().iterator();
        while (iterator.hasNext()) {
            final Map.Entry<LivingEntity, Long> entry = iterator.next();
            final LivingEntity target = entry.getKey();
            if (target.isDead() || !target.isValid()) {
                iterator.remove();
                continue;
            }
            final boolean friendly = UtilEntity.isEntityFriendly(caster, target);
            if (now - entry.getValue() > duration) {
                if (!friendly) {
                    glow(caster, UtilPlayer.getNearbyAllies(caster, target.getLocation(), 45.0), target, false);
                }
                state.get(target.getUniqueId(), MARKED_BY)
                        .filter(caster.getUniqueId()::equals)
                        .ifPresent(id -> state.remove(target.getUniqueId(), MARKED_BY));
                iterator.remove();
            } else if (friendly) {
                new ParticleBuilder(Particle.RAID_OMEN)
                        .location(target.getLocation())
                        .count(3)
                        .offset(0.3, 0.6, 0.3)
                        .speed(0)
                        .receivers(30)
                        .spawn();
            }
        }
        if (marks.isEmpty()) {
            state.remove(caster.getUniqueId(), MARKS);
        }
    }

    /**
     * The ranger catches their own upward arrow on its way down, and marks themself.
     */
    private void catchUpward(@NotNull Player caster, int level) {
        for (SkillProjectile tracked : arrows.getProjectiles().<SkillProjectile>of(caster, skill)) {
            if (!(tracked instanceof PreparedArrow prepared)) {
                continue;
            }
            final Arrow arrow = prepared.getArrow();
            if (!arrow.getScoreboardTags().contains(UPWARD) || !arrow.isValid() || arrow.getVelocity().getY() >= 0) {
                continue;
            }
            final RayTraceResult result = arrow.getWorld().rayTraceEntities(arrow.getLocation(),
                    arrow.getLocation().getDirection(), 0.5, 0.2, entity -> entity instanceof LivingEntity);
            if (result != null && caster.equals(result.getHitEntity())) {
                mark(caster, caster, level);
                arrow.remove();
                return;
            }
        }
    }

    /**
     * A marked ally's melee hit deals the extra damage, once.
     */
    @EventHandler
    public void onMarkedHit(DamageEvent event) {
        if (event.isCancelled() || !event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            return;
        }
        final LivingEntity damager = event.getDamager();
        if (damager == null) {
            return;
        }
        final UUID casterId = state.get(damager.getUniqueId(), MARKED_BY).orElse(null);
        final Player caster = casterId == null ? null : Bukkit.getPlayer(casterId);
        if (caster == null || !UtilEntity.isEntityFriendly(caster, damager)) {
            return;
        }
        final int level = levels.getEffectiveLevel(caster, skill);
        event.addModifier(new SkillDamageModifier.Flat(skill,
                skill.stat(caster, SkillStat.DAMAGE, skill.getExtraDamage(level))));
        state.remove(damager.getUniqueId(), MARKED_BY);
        state.get(caster.getUniqueId(), MARKS).ifPresent(marks -> marks.remove(damager));
        event.getDamagee().getWorld().playSound(event.getDamagee().getLocation(), Sound.ENTITY_WOLF_AMBIENT, 0.5f, 1.0f);
        final Component name = name(level);
        UtilMessage.message(damager, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(event.getDamagee().getName()).color(NamedTextColor.YELLOW), name);
        UtilMessage.message(event.getDamagee(), skill.getClassType().getDisplayName(), "champions.skill.hit-by-alt",
                Translations.keyOrText(damager.getName()).color(NamedTextColor.YELLOW), name);
    }

    private double duration(@NotNull Player caster, int level) {
        return skill.stat(caster, SkillStat.DURATION, skill.getDuration(level));
    }

    private @NotNull Component name(int level) {
        return skill.getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN));
    }

    private void glow(@NotNull Player caster, @NotNull List<Player> allies, @NotNull LivingEntity target, boolean on) {
        UtilPlayer.setGlowing(caster, target, on);
        for (Player ally : allies) {
            UtilPlayer.setGlowing(ally, target, on);
        }
    }

    @Override
    protected void trail(@NotNull Location location) {
        new ParticleBuilder(Particle.RAID_OMEN)
                .location(location)
                .count(1)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .spawn();
    }
}
