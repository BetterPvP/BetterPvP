package me.mykindos.betterpvp.core.world.settler.crew;

import lombok.Value;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/** How big one job's crew can get, and how fast it works. */
@Value
public class CrewNumbers {

    /** No limits, with every Worker as strong as a common one. */
    public static final CrewNumbers PLAIN = new CrewNumbers(Integer.MAX_VALUE, Double.MAX_VALUE, 0.5, Map.of());

    int maxSize;
    /** The most times faster than its listed time a job can run. */
    double maxSpeed;
    /** What each point of strength beyond the minimum crew adds to a job's speed. */
    double extraSpeed;
    /** How many common Workers a Worker of each rarity counts for in a job's speed. */
    @NotNull Map<SettlerRarity, Double> strengths;

    public double strength(@NotNull SettlerRarity rarity) {
        return strengths.getOrDefault(rarity, 1.0);
    }

    /**
     * How many times faster than its listed time {@code crew} runs a job needing {@code minimum} Workers. The listed
     * time is for a minimum crew of common Workers, and all strength beyond that adds to the speed. Never below 1.
     */
    public double speed(@NotNull List<Settler> crew, int minimum) {
        final double strength = crew.stream().mapToDouble(settler -> strength(settler.getRarity())).sum();
        return Math.max(1, Math.min(1 + (strength - minimum) * extraSpeed, maxSpeed));
    }
}
