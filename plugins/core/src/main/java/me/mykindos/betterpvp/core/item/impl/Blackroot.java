package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:blackroot")
public class Blackroot extends BaseItem {

    @Inject
    Blackroot() {
        super(translatableName("core.item.blackroot.name"), Item.model("blackroot", 64), ItemGroup.MATERIAL, ItemRarity.RARE);
    }
}
