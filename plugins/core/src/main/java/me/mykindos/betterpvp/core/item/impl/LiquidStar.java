package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:liquid_star")
public class LiquidStar extends BaseItem {

    @Inject
    LiquidStar() {
        super(translatableName("core.item.liquid-star.name"), Item.model("liquid_star", 16), ItemGroup.MATERIAL, ItemRarity.EPIC);
    }
}
