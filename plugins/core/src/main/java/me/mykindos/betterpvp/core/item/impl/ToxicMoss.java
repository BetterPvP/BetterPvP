package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:toxic_dust")
public class ToxicMoss extends BaseItem {

    @Inject
    ToxicMoss() {
        super(translatableName("core.item.toxic-dust.name"), Item.model("toxic_dust", 64), ItemGroup.MATERIAL, ItemRarity.COMMON);
    }
}
