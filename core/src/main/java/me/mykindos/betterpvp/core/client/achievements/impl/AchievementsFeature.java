package me.mykindos.betterpvp.core.client.achievements.impl;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;

import java.util.Set;

/**
 * Core's achievements that are built from {@code achievements.yml}: kills, deaths, damage, healing, wins, boss and
 * dungeon clears and profession totals.
 */
public final class AchievementsFeature implements Feature {

    private final Set<IConfigAchievementLoader<?>> loaders;

    @Inject
    AchievementsFeature(@CoreAchievements Set<IConfigAchievementLoader<?>> loaders) {
        this.loaders = loaders;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder()
                .achievementLoaders(loaders.toArray(IConfigAchievementLoader<?>[]::new))
                .build();
    }
}
