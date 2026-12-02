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
@ItemKey("champions:assassin_boots")
@FallbackItem(value = Material.LEATHER_BOOTS, keepRecipes = true)
public class AssassinBoots extends ArmorItem {

    @Inject
    AssassinBoots(Champions champions) {
        super(champions, translatableName("champions.item.assassin-boots.name"), ItemStack.of(Material.LEATHER_BOOTS), ItemRarity.COMMON);
        addBaseComponent(new RoleArmorComponent(Role.ASSASSIN));
    }
}
