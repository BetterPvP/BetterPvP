package me.mykindos.betterpvp.core.client.achievements.loader;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.category.IAchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.category.SubCategory;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import org.reflections.Reflections;

import java.util.Set;

@Singleton
@CustomLog
public class CoreAchievementLoader extends AchievementLoader {
    @Inject
    public CoreAchievementLoader(Core plugin, AchievementManager achievementManager) {
        super(plugin, achievementManager);
    }

    @Override
    protected void loadAchievements(String packageName) {
        Reflections reflections = new Reflections(packageName);
        Set<Class<? extends IAchievement>> classes = plugin.notRegisteredByFeature(reflections.getSubTypesOf(IAchievement.class));
        loadAllAchievements(classes);
        Set<Class<? extends IConfigAchievementLoader>> loaderClasses = plugin.notRegisteredByFeature(reflections.getSubTypesOf(IConfigAchievementLoader.class));
        loadAllLoaderAchievements(loaderClasses);
    }

    @Override
    protected void loadAchievementCategories(String packageName) {
        Reflections reflections = new Reflections(packageName);
        Set<Class<? extends IAchievementCategory>> classes = plugin.notRegisteredByFeature(reflections.getSubTypesOf(IAchievementCategory.class));
        loadAll(classes);

        Set<Class<?>> subCategoryClasses = plugin.notRegisteredByFeature(reflections.getTypesAnnotatedWith(SubCategory.class));
        loadSubCategories(subCategoryClasses);

        plugin.saveConfig();
        log.info("Loaded {} categories for Core", count).submit();
    }
}
