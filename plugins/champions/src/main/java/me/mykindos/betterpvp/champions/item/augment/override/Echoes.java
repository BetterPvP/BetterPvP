package me.mykindos.betterpvp.champions.item.augment.override;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Echo's state (CLANS-220): schedules the recasts, and knows which player is recasting which skill right now, so the
 * echo's reduced strength applies to the numbers the skill reads while it recasts, and to nothing else.
 */
@Singleton
public class Echoes {

    private final BiConsumer<Runnable, Long> later;
    private final Map<UUID, Skill> echoing = new ConcurrentHashMap<>();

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
        echoing.put(player.getUniqueId(), skill);
        try {
            recast.run();
        } finally {
            echoing.remove(player.getUniqueId(), skill);
        }
    }

    /**
     * @return whether the player is recasting {@code skill} as an echo right now
     */
    public boolean isEchoing(@NotNull Player player, @NotNull Skill skill) {
        return Objects.equals(echoing.get(player.getUniqueId()), skill);
    }
}
