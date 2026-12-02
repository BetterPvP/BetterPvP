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
@ItemKey("champions:mage_leggings")
@FallbackItem(value = Material.GOLDEN_LEGGINGS, keepRecipes = true)
public class MageLeggings extends ArmorItem {

    @Inject
    MageLeggings(Champions champions) {
        super(champions, translatableName("champions.item.mage-leggings.name"), ItemStack.of(Material.GOLDEN_LEGGINGS), ItemRarity.COMMON);
        addBaseComponent(new RoleArmorComponent(Role.MAGE));
    }
}
