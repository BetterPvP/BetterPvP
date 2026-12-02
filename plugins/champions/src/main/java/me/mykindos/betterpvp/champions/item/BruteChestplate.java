package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.item.component.armor.RoleArmorComponent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.item.FallbackItem;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.model.ArmorItem;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

@Singleton
@ItemKey("champions:brute_chestplate")
@FallbackItem(value = Material.DIAMOND_CHESTPLATE, keepRecipes = true)
public class BruteChestplate extends ArmorItem {

    @Inject
    BruteChestplate(Champions champions) {
        super(champions, translatableName("champions.item.brute-chestplate.name"), ItemStack.of(Material.DIAMOND_CHESTPLATE), ItemRarity.COMMON);
        addBaseComponent(new RoleArmorComponent(Role.BRUTE));
    }
}
