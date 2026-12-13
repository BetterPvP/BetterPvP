package me.mykindos.betterpvp.core.client.achievements.impl;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.category.IAchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.category.SubCategory;
import me.mykindos.betterpvp.core.client.achievements.commands.AchievementsCommand;
import me.mykindos.betterpvp.core.client.achievements.listener.AchievementListener;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

import java.util.Set;

/**
 * Core's achievements across champions, clans, dungeons, events, games and professions, the ones built from
 * {@code achievements.yml}, the categories they are shown in, tracking progress towards them, and
 * {@code /achievements}.
 */
public final class AchievementsFeature extends BaseFeature {

    private final Set<IAchievementCategory> categories;

    @Inject
    AchievementsFeature(@CoreAchievements Set<IAchievement> achievements,
                        @CoreAchievements Set<IConfigAchievementLoader<?>> loaders,
                        @CoreAchievements Set<IAchievementCategory> categories, AchievementListener listener,
                        AchievementsCommand command, AchievementManager manager) {
        this.categories = categories;
        nestSubCategories();
        listen(listener);
        command(command);
        // Every plugin's registered achievements re-read their settings on reload.
        reload(manager);
        provide().achievementCategories(categories).achievements(achievements).achievementLoaders(loaders);
    }

    /**
     * Puts each sub-category under the category its {@link SubCategory} names. The registry needs a sub-category's
     * parent set before it registers it.
     */
    private void nestSubCategories() {
        for (IAchievementCategory category : categories) {
            final SubCategory sub = category.getClass().getAnnotation(SubCategory.class);
            if (sub == null) {
                continue;
            }
            final IAchievementCategory parent = categories.stream()
                    .filter(sub.value()::isInstance)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(category.getClass().getSimpleName()
                            + " names " + sub.value().getSimpleName() + " as its parent, which is not a core category"));
            category.setParent(parent.getNamespacedKey());
            parent.addChild(category);
        }
    }
}
