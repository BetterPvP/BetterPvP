package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Marks on the skill casts running right now, such as "this is an echo of Fissure", carried into the work a cast
 * leaves for later. A stat modifier that depends on how a skill was cast asks {@link #isMarked} while the skill reads
 * its numbers. Most casts read them while they start, but some hit on later ticks (Fissure rises a block a tick), so
 * a cast {@linkplain #capture captures} the marks as it starts and runs its later work {@linkplain Captured#run inside
 * them}: the mark then applies to the whole cast, and not to a normal cast of the same skill that overlaps it.
 * <p>
 * The marks belong to the call in progress on this thread, the way a description's viewer does in {@code Skill}, so
 * they are a thread-local rather than a service: skills read them on the main thread, and a mark never outlives the
 * call that set it.
 */
public final class CastScope {

    private static final ThreadLocal<List<Mark>> CURRENT = ThreadLocal.withInitial(List::of);

    private CastScope() {
    }

    /**
     * One mark: {@code kind} on the player's cast of the skill.
     */
    public record Mark(@NotNull UUID player, @NotNull IChampionsSkill skill, @NotNull Object kind) {
    }

    /**
     * Runs {@code task} with {@code kind} marked on the player's cast of {@code skill}.
     */
    public static void run(@NotNull Player player, @NotNull IChampionsSkill skill, @NotNull Object kind,
                           @NotNull Runnable task) {
        final List<Mark> marks = new ArrayList<>(CURRENT.get());
        marks.add(new Mark(player.getUniqueId(), skill, kind));
        new Captured(List.copyOf(marks)).run(task);
    }

    /**
     * @return whether the player's cast of {@code skill} running right now is marked with {@code kind}
     */
    public static boolean isMarked(@NotNull Player player, @NotNull IChampionsSkill skill, @NotNull Object kind) {
        for (Mark mark : CURRENT.get()) {
            if (mark.skill() == skill && mark.kind().equals(kind) && mark.player().equals(player.getUniqueId())) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return the marks right now, to run the cast's later work inside
     */
    public static @NotNull Captured capture() {
        final List<Mark> marks = CURRENT.get();
        return marks.isEmpty() ? Captured.NONE : new Captured(marks);
    }

    /**
     * @return {@code task}, running inside the marks there are right now
     */
    public static @NotNull Runnable carry(@NotNull Runnable task) {
        final Captured captured = capture();
        return captured == Captured.NONE ? task : () -> captured.run(task);
    }

    /**
     * The marks of a cast, kept for its later work.
     */
    public record Captured(@NotNull List<Mark> marks) {

        /** No marks: the work runs as it is. */
        public static final Captured NONE = new Captured(List.of());

        /**
         * Runs {@code task} inside these marks, then puts back the ones there were.
         */
        public void run(@NotNull Runnable task) {
            if (marks.isEmpty()) {
                task.run();
                return;
            }
            final List<Mark> previous = CURRENT.get();
            CURRENT.set(marks);
            try {
                task.run();
            } finally {
                if (previous.isEmpty()) {
                    CURRENT.remove();
                } else {
                    CURRENT.set(previous);
                }
            }
        }
    }
}
