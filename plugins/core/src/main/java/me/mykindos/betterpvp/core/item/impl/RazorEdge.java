package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:razor_edge")
public class RazorEdge extends BaseItem {

    @Inject
    RazorEdge() {
        super(translatableName("core.item.razor-edge.name"), Item.model("razor_edge", 64), ItemGroup.MATERIAL, ItemRarity.RARE);
    }
}
