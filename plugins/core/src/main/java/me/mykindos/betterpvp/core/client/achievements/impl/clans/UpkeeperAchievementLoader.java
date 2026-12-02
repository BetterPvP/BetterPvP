package me.mykindos.betterpvp.core.client.achievements.impl.clans;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategories;
import me.mykindos.betterpvp.core.client.achievements.types.SingleSimpleAchievementConfigLoader;
import org.bukkit.NamespacedKey;

@Singleton
@CustomLog
public class UpkeeperAchievementLoader extends SingleSimpleAchievementConfigLoader<UpkeeperAchievement> {

    @Inject
    UpkeeperAchievementLoader(Core plugin) {
        super(plugin);
    }

    @Override
    public NamespacedKey getTypeKey() {
        return AchievementCategories.CLANS_ENERGY_COLLECTED_TYPE;
    }

    @Override
    protected UpkeeperAchievement instanstiateAchievement(NamespacedKey key, Double goal) {
        return new UpkeeperAchievement(key, goal.intValue());
    }
}

