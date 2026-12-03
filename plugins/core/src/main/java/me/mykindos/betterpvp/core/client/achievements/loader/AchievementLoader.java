package me.mykindos.betterpvp.core.client.achievements.loader;

import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.category.IAchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;

import java.util.Collection;

/**
 * Registers the achievements, achievement loaders and categories a plugin's features built, reading their settings
 * from that plugin's {@code achievements.yml}.
 */
public class AchievementLoader {

    private final BPvPPlugin plugin;
    private final AchievementManager achievementManager;

    public AchievementLoader(BPvPPlugin plugin, AchievementManager achievementManager) {
        this.plugin = plugin;
        this.achievementManager = achievementManager;
    }

    public void load(IAchievement achievement) {
        achievement.loadConfig(plugin.getConfig("achievements"));
        achievementManager.addObject(achievement.getNamespacedKey(), achievement, plugin);
    }

    /** Registers the achievements the loader reads from {@code achievements.yml}. */
    public void loadLoader(IConfigAchievementLoader<?> achievementLoader) {
        Collection<? extends IAchievement> achievements =
                achievementLoader.loadAchievements(plugin.getConfig("achievements"));
        plugin.saveConfig();
        for (IAchievement achievement : achievements) {
            achievementManager.addObject(achievement.getNamespacedKey(), achievement, plugin);
        }
        plugin.saveConfig();
    }

    /** A sub-category must already have its parent set. */
    public void loadCategory(IAchievementCategory category) {
        achievementManager.getAchievementCategoryManager().addObject(category.getNamespacedKey(), category);
    }
}
