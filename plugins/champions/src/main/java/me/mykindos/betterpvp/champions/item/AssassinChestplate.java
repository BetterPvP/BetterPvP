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
@ItemKey("champions:assassin_chestplate")
@FallbackItem(value = Material.LEATHER_CHESTPLATE, keepRecipes = true)
public class AssassinChestplate extends ArmorItem {

    @Inject
    AssassinChestplate(Champions champions) {
        super(champions, translatableName("champions.item.assassin-chestplate.name"), ItemStack.of(Material.LEATHER_CHESTPLATE), ItemRarity.COMMON);
        addBaseComponent(new RoleArmorComponent(Role.ASSASSIN));
    }
}
