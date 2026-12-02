package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:overcharged_crystal")
public class OverchargedCrystal extends BaseItem {

    @Inject
    OverchargedCrystal() {
        super(translatableName("core.item.overcharged-crystal.name"), Item.model("overcharged_crystal", 16), ItemGroup.MATERIAL, ItemRarity.EPIC);
    }
}
