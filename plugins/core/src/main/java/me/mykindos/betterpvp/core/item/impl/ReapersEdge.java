package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:reapers_edge")
public class ReapersEdge extends BaseItem {

    @Inject
    ReapersEdge() {
        super(translatableName("core.item.reapers-edge.name"), Item.model("reapers_edge", 64), ItemGroup.MATERIAL, ItemRarity.LEGENDARY);
    }
}
