package me.mykindos.betterpvp.core.client.achievements.impl.clans;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategories;
import me.mykindos.betterpvp.core.client.achievements.types.SingleSimpleAchievement;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.client.stats.impl.clans.ClanWrapperStat;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.server.Period;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;

import java.util.List;

@CustomLog
@Singleton
@BPvPListener
public class PillagedAchievement extends SingleSimpleAchievement {
    @Inject
    PillagedAchievement() {
        super("Our Hour of Need",
                new NamespacedKey("clans", "pillage_defend"),
                AchievementCategories.CLANS,
                StatFilterType.ALL,
                1L,
                ClanWrapperStat.builder()
                        .wrappedStat(ClientStat.CLANS_DEFEND_PILLAGE)
                        .build()
        );
    }

    @Override
    public Material getMaterial(StatContainer container, StatFilterType type, Period period) {
        return Material.END_CRYSTAL;
    }

    @Override
    public List<String> getStringDescription(StatContainer container, StatFilterType type, Period period) {
        return List.of("Be pillaged by another Clan");
    }
}
