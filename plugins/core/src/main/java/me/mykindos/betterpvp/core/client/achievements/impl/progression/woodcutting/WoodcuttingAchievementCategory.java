package me.mykindos.betterpvp.core.client.achievements.impl.progression.woodcutting;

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
public class WoodcuttingAchievementCategory extends AchievementCategory {

    @Inject
    WoodcuttingAchievementCategory() {
        super(AchievementCategories.PROGRESSION_WOODCUTTING);
    }

    @Override
    public ItemView getItemView() {
        return ItemView.builder()
                .material(Material.IRON_AXE)
                .displayName(Translations.component("core.achievement.category.woodcutting.name").color(NamedTextColor.WHITE))
                .build();
    }
}

