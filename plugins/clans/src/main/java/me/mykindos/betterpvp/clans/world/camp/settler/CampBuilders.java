package me.mykindos.betterpvp.clans.world.camp.settler;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.crew.BuilderStats;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a camp's Builders bring to a job: their rarity's numbers, and what their trade adds on the jobs it suits.
 */
@Singleton
public class CampBuilders {

    private final SettlerConfig config;

    @Inject
    CampBuilders(@NotNull SettlerConfig config) {
        this.config = config;
    }

    public @NotNull BuilderStats stats(@NotNull Settler settler, @NotNull Job job) {
        final SettlerConfig.BuilderNumbers base = config.builder(settler.getRarity());
        final Optional<SettlerConfig.Trade> trade = config.trade(settler.getSpecialty());

        int workforce = base.getWorkforce();
        double bonus = 0;
        if (trade.isPresent()) {
            workforce += trade.get().getWorkforce();
            if (trade.get().getResource() != null && mostly(job, trade.get().getResource())) {
                bonus += trade.get().getSpecialty();
            }
        }

        return new BuilderStats(workforce, base.getSpeed() * (1 + bonus), base.getEfficiency(),
                settler.getSpecialty(), trade.map(SettlerConfig.Trade::getCompatible).orElse(Set.of()));
    }

    /** Whether most of what {@code job} cost was {@code resource}. A tie is no one resource. */
    static boolean mostly(@NotNull Job job, @NotNull String resource) {
        final Map<String, Integer> amounts = job.getSpent().getAmounts();
        final int wanted = amounts.getOrDefault(resource, 0);
        return wanted > 0 && amounts.entrySet().stream()
                .noneMatch(entry -> !entry.getKey().equals(resource) && entry.getValue() >= wanted);
    }
}
