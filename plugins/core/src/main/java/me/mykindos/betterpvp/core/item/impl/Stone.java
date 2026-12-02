package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:stone")
public class Stone extends BaseItem {

    @Inject
    Stone() {
        super(translatableName("core.item.stone.name"), Item.model("stone", 64), ItemGroup.MATERIAL, ItemRarity.COMMON);
    }

}
