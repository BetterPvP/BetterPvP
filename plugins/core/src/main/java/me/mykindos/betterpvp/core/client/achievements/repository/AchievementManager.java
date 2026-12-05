package me.mykindos.betterpvp.core.client.achievements.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategoryManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.manager.Manager;
import me.mykindos.betterpvp.core.server.Period;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.NamespacedKey;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
@Singleton
@CustomLog
public class AchievementManager extends Manager<NamespacedKey, IAchievement> implements Reloadable {
    @Getter
    private final AchievementCategoryManager achievementCategoryManager;
    private final ClientManager clientManager;
    //todo, update this across server instances
    //Period, Achievement, TotalCount
    private final ConcurrentMap<NamespacedKey, Integer> totalAllAchievementCompletions;
    private final ConcurrentMap<Season, ConcurrentMap<NamespacedKey, Integer>> totalSeasonCompletions;
    private final ConcurrentMap<Realm, ConcurrentMap<NamespacedKey, Integer>> totalRealmCompletions;
    private final AchievementCompletionRepository achievementCompletionRepository;
    /**
     * Index: watched-stat key -> achievements that care about that stat.
     * Built incrementally as achievements are registered via {@link #addObject(NamespacedKey, IAchievement, BPvPPlugin)}.
     */
    private final ConcurrentMap<IStat, Set<IAchievement>> statIndex = new ConcurrentHashMap<>();
    /**
     * Maps each achievement key to the plugin that registered it, so we can reload configs correctly.
     */
    private final ConcurrentMap<NamespacedKey, BPvPPlugin> achievementPlugins = new ConcurrentHashMap<>();
    @Inject
    AchievementManager(AchievementCategoryManager achievementCategoryManager,
                       AchievementCompletionRepository achievementCompletionRepository,
                       Core core,
                       ClientManager clientManager) {
        this.achievementCategoryManager = achievementCategoryManager;
        this.achievementCompletionRepository = achievementCompletionRepository;
        this.clientManager = clientManager;
        totalAllAchievementCompletions = new ConcurrentHashMap<>();
        totalSeasonCompletions = new ConcurrentHashMap<>();
        totalRealmCompletions = new ConcurrentHashMap<>();
        updateTotalAchievementCompletions();
    }
    /**
     * Register an achievement and associate it with its owning plugin.
     * Builds the stat-to-achievement index from the achievement watched stats.
     */
    public void addObject(NamespacedKey key, IAchievement achievement, BPvPPlugin plugin) {
        achievement.bind(this);
        super.addObject(key, achievement);
        achievementPlugins.put(key, plugin);
        for (IStat watchedStat : achievement.getWatchedStats()) {
            statIndex.computeIfAbsent(watchedStat, k -> ConcurrentHashMap.newKeySet())
                    .add(achievement);
        }
    }
    /**
     * Returns all achievements that have a watched stat which contains the given stat.
     * Used by the centralised event handler to avoid iterating every achievement on every stat change.
     */
    public Set<IAchievement> getAchievementsForStat(IStat eventStat) {
        Set<IAchievement> result = new HashSet<>();
        for (Map.Entry<IStat, Set<IAchievement>> entry : statIndex.entrySet()) {
            if (entry.getKey().containsStat(eventStat)) {
                result.addAll(entry.getValue());
            }
        }
        return result;
    }
    /**
     * Re-reads each achievement config section from its owning plugin achievements config.
     * Called automatically when the plugin is reloaded.
     */
    @Override
    public void reload() {
        getObjects().forEach((key, achievement) -> {
            BPvPPlugin plugin = achievementPlugins.get(key);
            if (plugin == null) {
                log.warn("No plugin registered for achievement {}, skipping config reload", key.asString()).submit();
                return;
            }
            try {
                achievement.loadConfig(plugin.getConfig("achievements"));
            } catch (Exception e) {
                log.error("Failed to reload config for achievement {}", key.asString(), e).submit();
            }
        });
        log.info("Reloaded {} achievement configs", getObjects().size()).submit();
    }
    public CompletableFuture<Void> loadAchievementCompletionsAsync(Client client) {
        return achievementCompletionRepository.loadForContainer(client.getStatContainer())
                .exceptionally(throwable -> {
                    log.error("Failed to load achievement completions for {}", client.getName(), throwable).submit();
                    return null;
                })
                .thenAccept(completions -> {
                    try {
                        completions.forEach(completion -> {
                            getObject(completion.getKey()).ifPresentOrElse(achievement -> {
                                int total = getTotalCompletion(achievement, completion.getPeriod());
                                completion.setTotalCompletions(total);
                            }, () -> log.warn("Achievement {} not found for completion, skipping total update for {}",
                                    completion.getKey(), client.getName()).submit());
                        });
                        client.getStatContainer().getAchievementCompletions().addLoaded(completions);
                    } catch (Exception e) {
                        log.error("Failed to process loaded achievement completions for {}", client.getName(), e).submit();
                    }
                });
    }
    /**
     * Completes {@code achievement} for the container in {@code period} and saves it, unless it is already completed.
     * The completion is recorded before the save starts, so stat changes that arrive while it runs see it completed
     * instead of saving it again.
     *
     * @return whether this call completed it. Only that caller should tell the player and give the rewards
     */
    public boolean saveCompletion(StatContainer container, IAchievement achievement, Period period) {
        final AchievementCompletion completion = achievementCompletionRepository.newCompletion(container, achievement, period);
        if (!container.getAchievementCompletions().addIfAbsent(completion)) {
            return false;
        }
        log.info("Saving completion of {} for {}", achievement.getName(), container.getClient().getName()).submit();
        achievementCompletionRepository.saveCompletion(container, completion)
                .thenRun(() -> updateTotalCompletions(achievement, period));
        return true;
    }
    public int getTotalCompletion(IAchievement achievement, Period period) {
        return switch (achievement.getAchievementFilterType()) {
            case ALL -> totalAllAchievementCompletions.getOrDefault(achievement.getNamespacedKey(), 0);
            case SEASON -> {
                if (period == null) {
                    log.warn("SEASON achievement {} has a null period, defaulting total to 0", achievement.getNamespacedKey()).submit();
                    yield 0;
                }
                ConcurrentMap<NamespacedKey, Integer> seasonMap = totalSeasonCompletions.get((Season) period);
                yield seasonMap == null ? 0 : seasonMap.getOrDefault(achievement.getNamespacedKey(), 0);
            }
            case REALM -> {
                if (period == null) {
                    log.warn("REALM achievement {} has a null period, defaulting total to 0", achievement.getNamespacedKey()).submit();
                    yield 0;
                }
                ConcurrentMap<NamespacedKey, Integer> realmMap = totalRealmCompletions.get((Realm) period);
                yield realmMap == null ? 0 : realmMap.getOrDefault(achievement.getNamespacedKey(), 0);
            }
        };
    }
    public void updateTotalCompletions(IAchievement achievement, Period period) {
        int total = 0;
        switch (achievement.getAchievementFilterType()) {
            case ALL ->
                total = totalAllAchievementCompletions.compute(achievement.getNamespacedKey(),
                        (key, value) -> value == null ? 1 : value + 1);
            case SEASON ->
                total = totalSeasonCompletions.computeIfAbsent((Season) period, k -> new ConcurrentHashMap<>())
                        .compute(achievement.getNamespacedKey(), (key, value) -> value == null ? 1 : value + 1);
            case REALM ->
                total = totalRealmCompletions.computeIfAbsent((Realm) period, k -> new ConcurrentHashMap<>())
                        .compute(achievement.getNamespacedKey(), (key, value) -> value == null ? 1 : value + 1);
        }
        final int finalTotal = total;
        clientManager.getLoaded().forEach(client ->
                client.getStatContainer().getAchievementCompletions()
                        .getCompletion(achievement, period)
                        .ifPresent(c -> c.setTotalCompletions(finalTotal)));
    }
    public CompletableFuture<Void> updateTotalAchievementCompletions() {
        totalAllAchievementCompletions.clear();
        totalSeasonCompletions.clear();
        totalRealmCompletions.clear();
        return achievementCompletionRepository.updateTotalCompletions(
                totalAllAchievementCompletions,
                totalSeasonCompletions,
                totalRealmCompletions
        ).thenApply(n -> {
            try {
                clientManager.getLoaded().forEach(client -> {
                    client.getStatContainer().getAchievementCompletions().getAllMap().forEach((key, completion) -> {
                        Integer total = totalAllAchievementCompletions.getOrDefault(key, 1);
                        completion.setTotalCompletions(total);
                    });
                    client.getStatContainer().getAchievementCompletions().getSeasonMap().forEach((period, map) ->
                            map.forEach((key, completion) -> {
                                Integer total = totalSeasonCompletions.get(period).getOrDefault(key, 1);
                                completion.setTotalCompletions(total);
                            }));
                    client.getStatContainer().getAchievementCompletions().getRealmMap().forEach((period, map) ->
                            map.forEach((key, completion) -> {
                                Integer total = totalRealmCompletions.get(period).getOrDefault(key, 1);
                                completion.setTotalCompletions(total);
                            }));
                });
                return null;
            } catch (Exception e) {
                log.error("Error updating achievement completion totals", e).submit();
                return null;
            }
        });
    }
}