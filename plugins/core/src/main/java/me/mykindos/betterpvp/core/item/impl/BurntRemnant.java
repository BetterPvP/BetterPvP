package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:burnt_remnant")
public class BurntRemnant extends BaseItem {

    @Inject
    BurntRemnant() {
        super(translatableName("core.item.burnt-remnant.name"), Item.model("burnt_remnant", 1), ItemGroup.MATERIAL, ItemRarity.LEGENDARY);
    }
}
