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
@ItemKey("champions:knight_leggings")
@FallbackItem(value = Material.IRON_LEGGINGS, keepRecipes = true)
public class KnightLeggings extends ArmorItem {

    @Inject
    KnightLeggings(Champions champions) {
        super(champions, translatableName("champions.item.knight-leggings.name"), ItemStack.of(Material.IRON_LEGGINGS), ItemRarity.COMMON);
        addBaseComponent(new RoleArmorComponent(Role.KNIGHT));
    }
}
