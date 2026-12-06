package me.mykindos.betterpvp.progression.profession.fishing.leaderboards;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.SneakyThrows;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.stats.LeaderboardCategory;
import me.mykindos.betterpvp.core.stats.LeaderboardSync;
import me.mykindos.betterpvp.core.stats.PlayerLeaderboard;
import me.mykindos.betterpvp.core.stats.SearchOptions;
import me.mykindos.betterpvp.core.stats.sort.SortType;
import me.mykindos.betterpvp.core.stats.sort.Sorted;
import me.mykindos.betterpvp.core.stats.sort.TemporalSort;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.progression.profession.fishing.repository.FishingRepository;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@CustomLog
@Singleton
public class FishingCountLeaderboard extends PlayerLeaderboard<Long> implements Sorted {

    private final FishingRepository fishingRepository;

    @Inject
    public FishingCountLeaderboard(Database database, LeaderboardSync leaderboardSync, ClientManager clientManager,
                                   FishingRepository fishingRepository) {
        super(database, leaderboardSync, clientManager);
        this.fishingRepository = fishingRepository;
        init();
    }

    @Override
    public String getName() {
        return "Total Fish Caught";
    }

    @Override
    public LeaderboardCategory getCategory() {
        return LeaderboardCategory.PROFESSION;
    }

    @Override
    public Description getDescription() {
        return Description.builder()
                .icon(ItemView.builder()
                        .material(Material.FISHING_ROD)
                        .displayName(Component.text("Fishing Count", NamedTextColor.GREEN))
                        .build())
                .build();
    }

    @Override
    public Comparator<Long> getSorter(SearchOptions searchOptions) {
        return Comparator.comparing(Long::intValue).reversed();
    }

    @Override
    public SortType [] acceptedSortTypes() {
        return TemporalSort.values();
    }

    @Override
    protected Long join(Long value, Long add) {
        return value + add;
    }

    @Override
    @SneakyThrows
    protected Long fetch(@NotNull SearchOptions options, @NotNull Database database, @NotNull UUID entry) {
        final TemporalSort type = (TemporalSort) Objects.requireNonNull(options.getSort());
        return fishingRepository.getFishCaught(entry, type).join();
    }

    @Override
    @SneakyThrows
    protected Map<UUID, Long> fetchAll(@NotNull SearchOptions options, @NotNull Database database) {
        final TemporalSort type = (TemporalSort) Objects.requireNonNull(options.getSort());
        return fishingRepository.getTopFishCaughtCount(type).join();
    }
}
