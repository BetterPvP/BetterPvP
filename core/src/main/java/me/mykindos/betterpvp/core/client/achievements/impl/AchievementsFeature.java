package me.mykindos.betterpvp.core.client.achievements.impl;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;

import java.util.Set;

/**
 * Core's achievements across champions, clans, dungeons, events, games and professions, and the ones built from
 * {@code achievements.yml}.
 */
public final class AchievementsFeature implements Feature {

    private final Set<IAchievement> achievements;
    private final Set<IConfigAchievementLoader<?>> loaders;

    @Inject
    AchievementsFeature(@CoreAchievements Set<IAchievement> achievements,
                        @CoreAchievements Set<IConfigAchievementLoader<?>> loaders) {
        this.achievements = achievements;
        this.loaders = loaders;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder()
                .achievements(achievements.toArray(IAchievement[]::new))
                .achievementLoaders(loaders.toArray(IConfigAchievementLoader<?>[]::new))
                .build();
    }
}
