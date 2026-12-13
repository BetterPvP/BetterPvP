package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.core.item.FallbackItem;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

@Singleton
@ItemKey("core:rustic_axe")
@FallbackItem(value = Material.WOODEN_AXE, keepRecipes = true)
public class RusticAxe extends WeaponItem {

    @Inject
    RusticAxe(Champions champions) {
        super(champions, translatableName("champions.item.rustic-axe.name"), ItemStack.of(Material.WOODEN_AXE), ItemRarity.COMMON);
    }

}
