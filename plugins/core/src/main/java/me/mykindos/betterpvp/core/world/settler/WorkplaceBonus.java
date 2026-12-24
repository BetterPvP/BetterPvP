package me.mykindos.betterpvp.core.world.settler;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * What the settlers working at a workplace add to it together. Each brings its own share, and the total stops at the workplace's cap.
 */
public final class WorkplaceBonus {

    private WorkplaceBonus() {
    }

    /** The settlers at work at {@code workplace}. */
    public static @NotNull List<Settler> residents(@NotNull Roster roster, @NotNull String workplace) {
        return roster.assignedTo(workplace);
    }

    /** Every resident's {@code share}, added up and capped at {@code cap}. */
    public static double total(@NotNull List<Settler> residents, @NotNull ToDoubleFunction<Settler> share, double cap) {
        return Math.min(cap, residents.stream().mapToDouble(share).sum());
    }
}
