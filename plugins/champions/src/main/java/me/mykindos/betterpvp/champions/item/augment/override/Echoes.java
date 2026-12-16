package me.mykindos.betterpvp.champions.item.augment.override;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.CastScope;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.item.augment.OverrideStats;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.function.BiConsumer;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.STRENGTH;

/**
 * Echo's state (CLANS-220): schedules the recasts, and marks each recast as an echo ({@link CastScope}), so the echo's
 * reduced strength applies to the numbers the recast reads, including those its later work reads (Fissure's rising
 * path), and to nothing else.
 */
@Singleton
public class Echoes {

    /**
     * Echo's reduced strength on the damage, healing and duration its recast reads. A projectile skill's echo carries
     * its strength on the projectile instead, so its reads keep their full value.
     */
    public static final OverrideStats RECAST_STRENGTH = (use, stat) ->
            (stat == SkillStat.DAMAGE || stat == SkillStat.HEALING || stat == SkillStat.DURATION)
                    && !(use.own() instanceof ProjectileSkillInteraction<?, ?>)
                    && isEchoing(use.player(), use.skill())
                    ? SkillStatModification.multiplier(use.value(STRENGTH))
                    : SkillStatModification.NONE;

    private final BiConsumer<Runnable, Long> later;

    @Inject
    Echoes(Champions champions) {
        this((task, ticks) -> UtilServer.runTaskLater(champions, task, ticks));
    }

    /**
     * @param later runs a task a number of ticks later
     */
    public Echoes(@NotNull BiConsumer<Runnable, Long> later) {
        this.later = later;
    }

    /**
     * Run {@code recast} after {@code seconds}.
     */
    void schedule(double seconds, @NotNull Runnable recast) {
        later.accept(recast, Math.max(1L, Math.round(seconds * 20)));
    }

    /**
     * Run {@code recast} now, marked as the player's echo of {@code skill}.
     */
    void recast(@NotNull Player player, @NotNull Skill skill, @NotNull Runnable recast) {
        CastScope.run(player, skill, Echoes.class, recast);
    }

    /**
     * @return whether the player's cast of {@code skill} running right now is an echo: its recast, or the later work
     * of that recast
     */
    public static boolean isEchoing(@NotNull Player player, @NotNull Skill skill) {
        return CastScope.isMarked(player, skill, Echoes.class);
    }
}
