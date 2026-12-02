package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:toxic_gem")
public class ToxicGem extends BaseItem {

    @Inject
    ToxicGem() {
        super(translatableName("core.item.toxic-gem.name"), Item.model("toxic_gem", 16), ItemGroup.MATERIAL, ItemRarity.UNCOMMON);
    }
}
