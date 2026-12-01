package me.mykindos.betterpvp.core.client.achievements.impl.progression.fishing;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategories;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.category.SubCategory;
import me.mykindos.betterpvp.core.client.achievements.category.types.ProgressionCategory;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

@Singleton
@SubCategory(ProgressionCategory.class)
public class FishingAchievementCategory extends AchievementCategory {

    @Inject
    FishingAchievementCategory() {
        super(AchievementCategories.PROGRESSION_FISHING);
    }

    @Override
    public ItemView getItemView() {
        return ItemView.builder()
                .material(Material.FISHING_ROD)
                .displayName(Translations.component("core.achievement.category.fishing.name").color(NamedTextColor.WHITE))
                .build();
    }
}

