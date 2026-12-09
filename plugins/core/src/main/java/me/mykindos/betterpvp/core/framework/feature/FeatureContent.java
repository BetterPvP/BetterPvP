package me.mykindos.betterpvp.core.framework.feature;

import lombok.Value;
import me.mykindos.betterpvp.core.block.SmartBlock;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.category.IAchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.stats.Leaderboard;
import me.mykindos.betterpvp.core.tips.Tip;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * What a feature adds to core's registries. Each object is built already, so core only registers it.
 * <p>
 * Items take their key from {@code @ItemKey} on their class. Smart blocks take theirs from {@link SmartBlock#getKey()}.
 */
@Value
public class FeatureContent {

    public static final FeatureContent NONE = builder().build();

    Collection<BaseItem> items;
    Collection<Leaderboard<?, ?>> leaderboards;
    Collection<Tip> tips;
    Collection<IAchievementCategory> achievementCategories;
    Collection<IAchievement> achievements;
    Collection<IConfigAchievementLoader<?>> achievementLoaders;
    Collection<SmartBlock> smartBlocks;

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private final List<BaseItem> items = new ArrayList<>();
        private final List<Leaderboard<?, ?>> leaderboards = new ArrayList<>();
        private final List<Tip> tips = new ArrayList<>();
        private final List<IAchievementCategory> achievementCategories = new ArrayList<>();
        private final List<IAchievement> achievements = new ArrayList<>();
        private final List<IConfigAchievementLoader<?>> achievementLoaders = new ArrayList<>();
        private final List<SmartBlock> smartBlocks = new ArrayList<>();

        private Builder() {
        }

        public Builder items(BaseItem... items) {
            return items(List.of(items));
        }

        public Builder items(Collection<? extends BaseItem> items) {
            this.items.addAll(items);
            return this;
        }

        public Builder leaderboards(Leaderboard<?, ?>... leaderboards) {
            return leaderboards(List.of(leaderboards));
        }

        public Builder leaderboards(Collection<? extends Leaderboard<?, ?>> leaderboards) {
            this.leaderboards.addAll(leaderboards);
            return this;
        }

        public Builder tips(Tip... tips) {
            return tips(List.of(tips));
        }

        public Builder tips(Collection<? extends Tip> tips) {
            this.tips.addAll(tips);
            return this;
        }

        public Builder achievementCategories(IAchievementCategory... categories) {
            return achievementCategories(List.of(categories));
        }

        public Builder achievementCategories(Collection<? extends IAchievementCategory> categories) {
            this.achievementCategories.addAll(categories);
            return this;
        }

        public Builder achievements(IAchievement... achievements) {
            return achievements(List.of(achievements));
        }

        public Builder achievements(Collection<? extends IAchievement> achievements) {
            this.achievements.addAll(achievements);
            return this;
        }

        /** Loaders that build achievements from the settings in {@code achievements.yml}. */
        public Builder achievementLoaders(IConfigAchievementLoader<?>... loaders) {
            return achievementLoaders(List.of(loaders));
        }

        public Builder achievementLoaders(Collection<? extends IConfigAchievementLoader<?>> loaders) {
            this.achievementLoaders.addAll(loaders);
            return this;
        }

        public Builder smartBlocks(SmartBlock... smartBlocks) {
            return smartBlocks(List.of(smartBlocks));
        }

        public Builder smartBlocks(Collection<? extends SmartBlock> smartBlocks) {
            this.smartBlocks.addAll(smartBlocks);
            return this;
        }

        public FeatureContent build() {
            return new FeatureContent(List.copyOf(items), List.copyOf(leaderboards), List.copyOf(tips),
                    List.copyOf(achievementCategories), List.copyOf(achievements), List.copyOf(achievementLoaders),
                    List.copyOf(smartBlocks));
        }

    }

}
