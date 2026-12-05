package me.mykindos.betterpvp.champions.item.augment.override;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.CastScope;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.function.BiConsumer;

/**
 * Echo's state (CLANS-220): schedules the recasts, and marks each recast as an echo ({@link CastScope}), so the echo's
 * reduced strength applies to the numbers the recast reads, including those its later work reads (Fissure's rising
 * path), and to nothing else.
 */
@Singleton
public class Echoes {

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
    public boolean isEchoing(@NotNull Player player, @NotNull Skill skill) {
        return CastScope.isMarked(player, skill, Echoes.class);
    }
}
