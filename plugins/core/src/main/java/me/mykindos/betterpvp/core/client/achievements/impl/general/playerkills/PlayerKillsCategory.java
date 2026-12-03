package me.mykindos.betterpvp.core.client.achievements.impl.general.playerkills;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategories;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.category.SubCategory;
import me.mykindos.betterpvp.core.client.achievements.category.types.CombatCategory;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

@Singleton
/**
 * The category, which defines the types and display view
 */
@SubCategory(CombatCategory.class)
public class PlayerKillsCategory extends AchievementCategory {
    @Inject
    PlayerKillsCategory() {
        super(AchievementCategories.PLAYER_KILLS_TYPE);
    }

    @Override
    public ItemView getItemView() {
        return ItemView.builder()
                .material(Material.DIAMOND_SWORD)
                .displayName(Translations.component("core.achievement.category.player-kills.name").color(NamedTextColor.WHITE))
                .build();
    }
}

