package me.mykindos.betterpvp.champions.stats.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.champions.stats.repository.ChampionsStatsRepository;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatLeaderboard;
import me.mykindos.betterpvp.core.combat.stats.model.CombatData;
import me.mykindos.betterpvp.core.combat.stats.model.CombatSort;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.stats.LeaderboardCategory;
import me.mykindos.betterpvp.core.stats.LeaderboardSync;
import me.mykindos.betterpvp.core.stats.PlayerLeaderboard;
import me.mykindos.betterpvp.core.stats.SearchOptions;
import me.mykindos.betterpvp.core.stats.filter.FilterType;
import me.mykindos.betterpvp.core.stats.filter.Filtered;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardEntry;
import me.mykindos.betterpvp.core.stats.sort.SortType;
import me.mykindos.betterpvp.core.stats.sort.Sorted;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;
import org.jooq.Result;
import org.jooq.Table;
import org.jooq.exception.DataAccessException;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static me.mykindos.betterpvp.champions.database.jooq.Tables.GET_TOP_DEATHS_BY_CLASS;
import static me.mykindos.betterpvp.champions.database.jooq.Tables.GET_TOP_HIGHEST_KILLSTREAK_BY_CLASS;
import static me.mykindos.betterpvp.champions.database.jooq.Tables.GET_TOP_KDR_BY_CLASS;
import static me.mykindos.betterpvp.champions.database.jooq.Tables.GET_TOP_KILLSTREAK_BY_CLASS;
import static me.mykindos.betterpvp.champions.database.jooq.Tables.GET_TOP_KILLS_BY_CLASS;
import static me.mykindos.betterpvp.champions.database.jooq.Tables.GET_TOP_RATING_BY_CLASS;

@Singleton
@CustomLog
public final class ChampionsCombatLeaderboard extends PlayerLeaderboard<CombatData> implements Sorted, Filtered {

    private final ChampionsStatsRepository repository;
    private final GlobalCombatLeaderboard globalLeaderboard;

    @Inject
    ChampionsCombatLeaderboard(Database database, LeaderboardSync leaderboardSync, ClientManager clientManager,
                               ChampionsStatsRepository repository, GlobalCombatLeaderboard globalLeaderboard) {
        super(database, leaderboardSync, clientManager);
        this.repository = repository;
        this.globalLeaderboard = globalLeaderboard;
        globalLeaderboard.setViewable(false); // Disable to prevent conflicts
        init();
    }

    @Override
    public String getName() {
        return "Combat";
    }

    @Override
    public LeaderboardCategory getCategory() {
        return LeaderboardCategory.CHAMPIONS;
    }

    @Override
    public Description getDescription() {
        return Description.builder()
                .icon(ItemView.builder()
                        .material(Material.DIAMOND_SWORD)
                        .displayName(Component.text("Combat", NamedTextColor.RED))
                        .build())
                .build();
    }

    @Override
    public SortedSet<LeaderboardEntry<UUID, CombatData>> getTopTen(SearchOptions options) {
        final ChampionsFilter filter = (ChampionsFilter) Objects.requireNonNull(options.getFilter());
        if (filter == ChampionsFilter.GLOBAL) {
            final CombatSort sortType = (CombatSort) Objects.requireNonNull(options.getSort());
            final SearchOptions globalOptions = SearchOptions.builder().sort(sortType).build();
            return globalLeaderboard.getTopTen(globalOptions);
        }
        return super.getTopTen(options);
    }

    @Override
    public CompletableFuture<CombatData> getEntryData(SearchOptions searchOptions, UUID entry) {
        final ChampionsFilter filter = (ChampionsFilter) Objects.requireNonNull(searchOptions.getFilter());
        if (filter == ChampionsFilter.GLOBAL) {
            final CombatSort sortType = (CombatSort) Objects.requireNonNull(searchOptions.getSort());
            final SearchOptions globalOptions = SearchOptions.builder().sort(sortType).build();
            return globalLeaderboard.getEntryData(globalOptions, entry);
        }
        return super.getEntryData(searchOptions, entry);
    }

    @NotNull
    @Override
    public FilterType @NotNull [] acceptedFilters() {
        return ChampionsFilter.values();
    }

    @Override
    public SortType[] acceptedSortTypes() {
        return globalLeaderboard.acceptedSortTypes();
    }

    @Override
    public Comparator<CombatData> getSorter(SearchOptions searchOptions) {
        return globalLeaderboard.getSorter(searchOptions);
    }

    @Override
    protected CombatData join(CombatData value, CombatData add) {
        throw new UnsupportedOperationException("Cannot join combat data, only compute/replace");
    }

    @Override
    public Map<String, Component> describe(SearchOptions searchOptions, CombatData value) {
        return globalLeaderboard.describe(searchOptions, value);
    }

    @Override
    public CompletableFuture<Map<SearchOptions, Integer>> add(@NotNull UUID entryName, @NotNull CombatData add) {
        throw new UnsupportedOperationException("Cannot add combat data, only compute/replace");
    }

    @Override
    protected CombatData fetch(@NotNull SearchOptions options, @NotNull Database database, @NotNull UUID entry) {
        final ChampionsFilter filter = (ChampionsFilter) Objects.requireNonNull(options.getFilter());
        if (filter == ChampionsFilter.GLOBAL) {
            final CombatSort sortType = (CombatSort) Objects.requireNonNull(options.getSort());
            final SearchOptions globalOptions = SearchOptions.builder().sort(sortType).build();
            return globalLeaderboard.getEntryData(globalOptions, entry).join();
        }

        return repository.fetchDataAsync(entry).join().getCombatData(filter);
    }

    @Override
    protected Map<UUID, CombatData> fetchAll(@NotNull SearchOptions options, @NotNull Database database) {
        final ChampionsFilter filter = (ChampionsFilter) Objects.requireNonNull(options.getFilter());
        final Map<UUID, CombatData> map = new HashMap<>();
        final CombatSort sortType = (CombatSort) Objects.requireNonNull(options.getSort());
        if (filter == ChampionsFilter.GLOBAL) {
            final SearchOptions globalOptions = SearchOptions.builder().sort(sortType).build();
            final SortedSet<LeaderboardEntry<UUID, CombatData>> topTen = globalLeaderboard.getTopTen(globalOptions);
            topTen.forEach(entry -> map.put(entry.getKey(), entry.getValue()));
            return map;
        }

        final String className = Optional.ofNullable(filter.getRole()).map(Role::getName).orElse("");
        Table<?> proc = getStatement(className, sortType);

        try {
            Result<?> fetch = database.getDslContext().selectFrom(proc).fetch();
            fetch.forEach(combatRecord -> {
                final UUID gamer = UUID.fromString(combatRecord.get(0, String.class));
                // We can join this because fetchAll is run on a separate thread
                final CombatData data = repository.fetchDataAsync(gamer).join().getCombatData(filter);
                map.put(gamer, data);
            });
        } catch (DataAccessException e) {
            log.error("Failed to load combat rating leaderboard for type " + sortType, e).submit();
        }
        return map;
    }


private @NotNull Table<?> getStatement(String className, CombatSort sortType) {
    final int currentRealm = Core.getCurrentRealm().getId();
    final int topResults = 10;

    return switch (sortType) {
        case RATING -> GET_TOP_RATING_BY_CLASS(currentRealm, topResults, className);
        case KILLS -> GET_TOP_KILLS_BY_CLASS(currentRealm, topResults, className);
        case KDR -> GET_TOP_KDR_BY_CLASS(currentRealm, topResults, className);
        case KILLSTREAK -> GET_TOP_KILLSTREAK_BY_CLASS(currentRealm, topResults, className);
        case HIGHEST_KILLSTREAK -> GET_TOP_HIGHEST_KILLSTREAK_BY_CLASS(currentRealm, topResults, className);
        case DEATHS -> GET_TOP_DEATHS_BY_CLASS(currentRealm, topResults, className);
    };
}
}
