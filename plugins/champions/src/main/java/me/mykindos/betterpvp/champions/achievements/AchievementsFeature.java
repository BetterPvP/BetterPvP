package me.mykindos.betterpvp.champions.achievements;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.achievements.categories.ChampionsCategory;
import me.mykindos.betterpvp.champions.achievements.impl.UseAllSkillsAchievement;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The Champions achievement category and its achievements.
 */
public final class AchievementsFeature extends BaseFeature {

    @Inject
    AchievementsFeature(ChampionsCategory championsCategory,
            UseAllSkillsAchievement useAllSkillsAchievement) {
        provide().achievementCategories(championsCategory).achievements(useAllSkillsAchievement);
    }

}
