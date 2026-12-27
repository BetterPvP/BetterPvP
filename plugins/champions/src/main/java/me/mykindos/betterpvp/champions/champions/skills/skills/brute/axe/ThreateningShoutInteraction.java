package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.CastScope;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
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
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Threatening Shout, on right click with an axe: a sonic wave travels out along the brute's line of sight, two blocks
 * a tick, until it meets a block. Each enemy it reaches is damaged and made vulnerable, once, a moment after the wave
 * passes them.
 * <p>
 * The listener skill kept each wave in a map advanced by its updater; here each wave advances itself on a task, the
 * way Upheaval's eruption does, so the use ends on the click and a recast (Echo) shouts a second wave. Damage,
 * vulnerability duration and the hit radius go through the stat lookup.
 */
@Singleton
public class ThreateningShoutInteraction extends SkillInteraction<ThreateningShout> {

    /** Points of the wave each tick. */
    static final int POINTS_PER_TICK = 2;

    private final Champions champions;
    private final EffectManager effects;
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    ThreateningShoutInteraction(ThreateningShout skill, SkillLevelService levels, SkillCosts costs,
                                Champions champions, EffectManager effects,
                                DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.effects = effects;
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 2.0F, 2.0F);
        final List<Location> points = points(player);
        final Set<LivingEntity> damaged = new HashSet<>();
        // The wave strikes on later ticks, which read the damage as the cast does (an echo's included)
        final CastScope.Captured scope = CastScope.capture();

        new BukkitRunnable() {
            private int index = 0;

            @Override
            public void run() {
                if (index >= points.size() || !player.isOnline()) {
                    cancel();
                    return;
                }
                for (int i = 0; i < POINTS_PER_TICK && index < points.size(); i++) {
                    final Location point = points.get(index++);
                    point.getWorld().spawnParticle(Particle.SONIC_BOOM, point, 0, 0, 0, 0, 0);
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            scope.run(() -> strike(player, level, point, damaged));
                        }
                    }.runTaskLater(champions, skill.getTickDelay());
                }
            }
        }.runTaskTimer(champions, 1L, 1L);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * @return the wave's points along the brute's line of sight, one a block, up to the first block in the way
     */
    List<Location> points(Player player) {
        final Location start = player.getEyeLocation().add(player.getEyeLocation().getDirection().normalize()
                .multiply(skill.getStartDistance()));
        final List<Location> points = new ArrayList<>();
        for (int i = 0; i < skill.getDistance(); i++) {
            final Location point = start.clone().add(start.getDirection().normalize().multiply(i * 1.0));
            if (!BlockKinds.airFoliage(point.getBlock())) {
                break;
            }
            points.add(point);
        }
        return points;
    }

    /** The wave reaches the enemies around {@code point}, each one once. */
    void strike(Player player, int level, Location point, Set<LivingEntity> damaged) {
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius());
        for (LivingEntity target : UtilEntity.getNearbyEnemies(player, point, radius)) {
            if (!damaged.add(target)) {
                continue;
            }
            damageEventProcessor.processDamageEvent(new DamageEvent(target, player, null,
                    new SkillDamageCause(skill), skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level)),
                    "Threatening Shout"));
            effects.addEffect(target, EffectTypes.VULNERABILITY, skill.getVulnerabilityStrength(),
                    (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000L));
            UtilMessage.message(player, skill.getName(), "champions.skill.hit-target",
                    Translations.keyOrText(target.getName()).color(NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));
        }
    }
}
