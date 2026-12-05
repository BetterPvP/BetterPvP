package me.mykindos.betterpvp.core.client.achievements.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.jooq.Tables;
import me.mykindos.betterpvp.core.database.jooq.tables.records.GetAchievementCompletionsRecord;
import me.mykindos.betterpvp.core.database.jooq.tables.records.GetClientAchievementRanksRecord;
import me.mykindos.betterpvp.core.database.jooq.tables.records.GetTotalAchievementCompletionsRecord;
import me.mykindos.betterpvp.core.server.Period;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import static me.mykindos.betterpvp.core.database.jooq.tables.AchievementCompletions.ACHIEVEMENT_COMPLETIONS;
import static me.mykindos.betterpvp.core.utilities.SnowflakeIdGenerator.ID_GENERATOR;

@Singleton
@CustomLog
public class AchievementCompletionRepository {

    private final Database database;
    private final RealmManager realmManager;

    @Inject
    AchievementCompletionRepository(Database database, RealmManager realmManager) {
        this.database = database;
        this.realmManager = realmManager;
    }

    public CompletableFuture<Void> save(AchievementCompletion object) {
        final Period period = object.getPeriod();
        final Integer season = period instanceof Season s ? Integer.valueOf(s.getId()) : null;
        final Integer realm = period instanceof Realm r ? Integer.valueOf(r.getId()) : null;
        return database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            ctx.insertInto(ACHIEVEMENT_COMPLETIONS)
                    .set(ACHIEVEMENT_COMPLETIONS.ID, object.getId())
                    .set(ACHIEVEMENT_COMPLETIONS.CLIENT, object.getClient().getId())
                    .set(ACHIEVEMENT_COMPLETIONS.NAMESPACE, object.getKey().getNamespace())
                    .set(ACHIEVEMENT_COMPLETIONS.KEYNAME, object.getKey().getKey())
                    .set(ACHIEVEMENT_COMPLETIONS.TIMESTAMP, object.getTimestamp())
                    .set(ACHIEVEMENT_COMPLETIONS.SEASON, season)
                    .set(ACHIEVEMENT_COMPLETIONS.REALM, realm)
                    // Another server holding the same player may have saved it first. Its row is the completion
                    .onConflictDoNothing()
                    .execute();
        }).exceptionally(ex -> {
            log.error("Error saving achievement completion for client " + object.getClient().getName(), ex).submit();
            return null;
        });
    }

    @NotNull
    public CompletableFuture<AchievementCompletionsConcurrentHashMap> loadForContainer(final @NotNull StatContainer container) {
        final AchievementCompletionsConcurrentHashMap completions = new AchievementCompletionsConcurrentHashMap();
        return loadCompletions(container, completions).exceptionally(throwable -> {
            log.error("Error loading achievement completions for client {}", container.getClient().getName(), throwable).submit();
            return completions;})
                .thenCompose(v -> loadCompletionRanks(container, completions)).exceptionally(throwable -> {
                            log.error("Error loading achievement completion ranks for client {}", container.getClient().getName(), throwable).submit();
                            return completions;
                        }
                );
    }

    @Nullable
    private Period getPeriod(GetAchievementCompletionsRecord completion) {
        if (completion.getRealm() != null) {
            return realmManager.getObject(completion.getRealm()).orElseThrow();
        }
        if (completion.getSeason() != null) {
            return realmManager.getSeason(completion.getSeason()).orElseThrow();
        }
        return null;
    }

    private CompletableFuture<AchievementCompletionsConcurrentHashMap> loadCompletions(StatContainer container, AchievementCompletionsConcurrentHashMap completions) {
        return database.getAsyncDslContext().executeAsync(context -> {
            try {
                Tables.GET_ACHIEVEMENT_COMPLETIONS(context.configuration(), container.getClient().getId())
                        .forEach(completion -> {
                            final long completionId = completion.getId();
                            final String namespace = completion.getNamespace();
                            final String key = completion.getKeyname();
                            final LocalDateTime timestamp = completion.getTimeachieved();
                            final Period period = getPeriod(completion);
                            final AchievementCompletion achievementCompletion = new AchievementCompletion(completionId,
                                    container.getClient(),
                                    new NamespacedKey(namespace, key),
                                    StatFilterType.fromPeriod(period),
                                    period,
                                    timestamp
                            );
                            completions.addCompletion(achievementCompletion);
                        });
                return completions;
            } catch (Exception e) {
                log.error("Error loading achievement completions for client {}", container.getClient().getName(), e).submit();
                return completions;
            }
        });
    }

    @Nullable
    private Period getPeriod(GetClientAchievementRanksRecord completion) {
        if (completion.getRealm() != null) {
            return realmManager.getObject(completion.getRealm()).orElseThrow();
        }
        if (completion.getSeason() != null) {
            return realmManager.getSeason(completion.getSeason()).orElseThrow();
        }
        return null;
    }

    public CompletableFuture<AchievementCompletionsConcurrentHashMap> loadCompletionRanks(StatContainer statContainer, AchievementCompletionsConcurrentHashMap completions) {
        return database.getAsyncDslContext().executeAsync(context -> {
            try {
                Tables.GET_CLIENT_ACHIEVEMENT_RANKS(context.configuration(), statContainer.getClient().getId())
                        .forEach(achievementRank -> {
                            final String namespace = achievementRank.getNamespace();
                            final String keyName = achievementRank.getKeyname();
                            final NamespacedKey namespacedKey = new NamespacedKey(namespace, keyName);
                            final Period period = getPeriod(achievementRank);
                            final int rank = Math.toIntExact(achievementRank.getRank());
                            //loading a single completion means other completions will not exist
                            //holdover from previous of getting achievement ranks
                            completions.getCompletion(namespacedKey, StatFilterType.fromPeriod(period), period)
                                    .ifPresent(achievementCompletion -> achievementCompletion.setCompletedRank(rank));
                        });
                return completions;
            } catch (Exception e) {
                log.error("Error loading achievement completion ranks for client {}", statContainer.getClient().getName(), e).submit();
                return completions;
            }
        });
    }

    @Nullable
    private Period getPeriod(GetTotalAchievementCompletionsRecord completion) {
        if (completion.getRealm() != null) {
            return realmManager.getObject(completion.getRealm()).orElseThrow();
        }
        if (completion.getSeason() != null) {
            return realmManager.getSeason(completion.getSeason()).orElseThrow();
        }
        return null;
    }

    public CompletableFuture<Void> updateTotalCompletions(ConcurrentMap<NamespacedKey, Integer> allMap, ConcurrentMap<Season, ConcurrentMap<NamespacedKey, Integer>> seasonMap, ConcurrentMap<Realm, ConcurrentMap<NamespacedKey, Integer>> realmMap) {
        return database.getAsyncDslContext().executeAsyncVoid(context -> {
            try {
                Tables.GET_TOTAL_ACHIEVEMENT_COMPLETIONS(context.configuration())
                        .forEach(achievementTotal -> {
                            final String namespace = achievementTotal.getNamespace();
                            final String keyName = achievementTotal.getKeyname();
                            final NamespacedKey namespacedKey = new NamespacedKey(namespace, keyName);
                            final Period period = getPeriod(achievementTotal);
                            final int total = Math.toIntExact(achievementTotal.getTotal());
                            switch (period) {
                                case null -> allMap.put(namespacedKey, total);
                                case Season season ->
                                        seasonMap.computeIfAbsent(season, (k) -> new ConcurrentHashMap<>()).put(namespacedKey, total);
                                case Realm realm ->
                                        realmMap.computeIfAbsent(realm, (k) -> new ConcurrentHashMap<>()).put(namespacedKey, total);
                                default -> {
                                }
                            }
                        });
            } catch (Exception e) {
                log.error("Error loading total achievement completions", e).submit();
            }
        }).exceptionally(ex -> {
            log.error("Error loading total achievement completions", ex).submit();
            return null;
        });
    }


    /**
     * A new completion of {@code achievement} by the container's client, now, in {@code period}. It is not saved.
     */
    @NotNull
    public AchievementCompletion newCompletion(@NotNull StatContainer container, @NotNull IAchievement achievement, @Nullable Period period) {
        return new AchievementCompletion(ID_GENERATOR.nextId(),
                container.getClient(),
                achievement.getNamespacedKey(),
                achievement.getAchievementFilterType(),
                period,
                //in testing, db was not saving the timestamp with the same precision
                LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
        );
    }

    /**
     * Saves {@code completion}, then loads its rank onto it.
     */
    @NotNull
    public CompletableFuture<Void> saveCompletion(@NotNull StatContainer container, @NotNull AchievementCompletion completion) {
        return save(completion)
                .thenRun(() -> loadCompletionRanks(container, new AchievementCompletionsConcurrentHashMap().addCompletion(completion)));
    }
}
