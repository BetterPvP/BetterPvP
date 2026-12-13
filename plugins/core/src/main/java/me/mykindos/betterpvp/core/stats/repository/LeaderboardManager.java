package me.mykindos.betterpvp.core.stats.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.manager.Manager;
import me.mykindos.betterpvp.core.stats.Leaderboard;
import me.mykindos.betterpvp.core.stats.LeaderboardCategory;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Singleton
public final class LeaderboardManager extends Manager<String, Leaderboard<?, ?>> {

    @Inject
    LeaderboardManager() {
    }

    @Override
    public Optional<Leaderboard<?, ?>> getObject(String identifier) {
        return objects.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(identifier))
                .findFirst()
                .map(Map.Entry::getValue);
    }

    public Optional<Leaderboard<?, ?>> getViewableByName(String name) {
        return objects.entrySet().stream()
                .filter(e -> e.getValue().isViewable() && e.getValue().getName().equalsIgnoreCase(name))
                .findFirst()
                .map(Map.Entry::getValue);
    }

    public Map<String, ? extends Leaderboard<?, ?>> getViewable() {
        return getObjects().entrySet().stream()
                .filter(e -> e.getValue().isViewable())
                .collect(Collectors.toMap(entry -> entry.getValue().getName(), Map.Entry::getValue));
    }

    public Map<String, ? extends Leaderboard<?, ?>> getViewable(LeaderboardCategory category) {
        return getObjects().entrySet().stream()
                .filter(e -> e.getValue().isViewable() && e.getValue().getCategory() == category)
                .collect(Collectors.toMap(entry -> entry.getValue().getName(), Map.Entry::getValue));
    }
}
