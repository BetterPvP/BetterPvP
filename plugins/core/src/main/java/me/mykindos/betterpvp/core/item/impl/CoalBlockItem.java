package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.FallbackItem;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.fuel.FuelComponent;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

@Singleton
@ItemKey("core:coal_block")
@FallbackItem(value = Material.COAL_BLOCK, keepRecipes = true)
public class CoalBlockItem extends BaseItem {

    private static final ItemStack model;

    static {
        model = ItemStack.of(Material.COAL_BLOCK);
    }

    @Inject
    CoalBlockItem() {
        super(translatableName("core.item.coal-block.name"), model, ItemGroup.MATERIAL, ItemRarity.COMMON);
        addBaseComponent(new FuelComponent(90_000L, 800.0f));
    }
} 