package me.mykindos.betterpvp.progression.profession.mining.leaderboards;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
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
import me.mykindos.betterpvp.progression.profession.mining.MiningHandler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@CustomLog
@Singleton
public class MiningOresMinedLeaderboard extends PlayerLeaderboard<Long> implements Sorted {

    private final MiningHandler miningHandler;

    @Inject
    public MiningOresMinedLeaderboard(Database database, LeaderboardSync leaderboardSync, ClientManager clientManager,
                                      MiningHandler miningHandler) {
        super(database, leaderboardSync, clientManager);
        this.miningHandler = miningHandler;
        init();
    }

    @Override
    public String getName() {
        return "Total Ores Mined";
    }

    @Override
    public LeaderboardCategory getCategory() {
        return LeaderboardCategory.PROFESSION;
    }

    @Override
    public Description getDescription() {
        return Description.builder()
                .icon(ItemView.builder()
                        .material(Material.IRON_PICKAXE)
                        .flag(ItemFlag.HIDE_ATTRIBUTES)
                        .displayName(Component.text("Total Ores Mined", NamedTextColor.AQUA))
                        .build())
                .build();
    }

    @Override
    public Comparator<Long> getSorter(SearchOptions searchOptions) {
        return Comparator.comparing(Long::longValue).reversed();
    }

    @Override
    public SortType[] acceptedSortTypes() {
        return TemporalSort.values();
    }

    @Override
    protected Long join(Long value, Long add) {
        return value + add;
    }

    @Override
    protected Long fetch(@NotNull SearchOptions options, @NotNull Database database, @NotNull UUID entry) {
        // Runs on the leaderboard's own threads, never the main one
        final TemporalSort window = (TemporalSort) Objects.requireNonNull(options.getSort());
        return miningHandler.getMiningRepository().getOresMined(entry, miningHandler.getLeaderboardBlocks(), window).join();
    }

    @Override
    protected Map<UUID, Long> fetchAll(@NotNull SearchOptions options, @NotNull Database database) {
        final TemporalSort window = (TemporalSort) Objects.requireNonNull(options.getSort());
        return miningHandler.getMiningRepository().getTopOresMined(miningHandler.getLeaderboardBlocks(), window).join();
    }

}
