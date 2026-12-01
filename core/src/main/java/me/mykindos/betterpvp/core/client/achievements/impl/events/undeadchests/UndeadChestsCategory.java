package me.mykindos.betterpvp.core.client.achievements.impl.events.undeadchests;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategories;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.category.SubCategory;
import me.mykindos.betterpvp.core.client.achievements.category.types.EventCategory;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

@Singleton
/**
 * The category, which defines the types and display view
 */
@SubCategory(EventCategory.class)
public class UndeadChestsCategory extends AchievementCategory {
    @Inject
    UndeadChestsCategory() {
        super(AchievementCategories.EVENT_UNDEAD_CHESTS);
    }


    @Override
    public ItemView getItemView() {
        return ItemView.builder()
                .material(Material.ENDER_CHEST)
                .displayName(Translations.component("core.achievement.category.undead-chests.name").color(NamedTextColor.WHITE))
                .build();
    }
}
