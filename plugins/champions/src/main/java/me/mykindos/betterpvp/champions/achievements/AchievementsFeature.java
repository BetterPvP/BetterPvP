package me.mykindos.betterpvp.champions.achievements;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.achievements.categories.ChampionsCategory;
import me.mykindos.betterpvp.champions.achievements.impl.UseAllSkillsAchievement;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.category.IAchievementCategory;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;

import java.util.List;

/**
 * The Champions achievement category and its achievements.
 */
public final class AchievementsFeature implements Feature {

    private final List<IAchievementCategory> categories;
    private final List<IAchievement> achievements;

    @Inject
    AchievementsFeature(ChampionsCategory championsCategory,
            UseAllSkillsAchievement useAllSkillsAchievement) {
        this.categories = List.of(championsCategory);
        this.achievements = List.of(useAllSkillsAchievement);
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder()
                .achievementCategories(categories.toArray(IAchievementCategory[]::new))
                .achievements(achievements.toArray(IAchievement[]::new))
                .build();
    }

}
