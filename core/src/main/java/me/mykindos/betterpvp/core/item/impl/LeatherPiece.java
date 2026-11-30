package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:leather_piece")
public class LeatherPiece extends BaseItem {

    @Inject
    LeatherPiece() {
        super(translatableName("core.item.leather-piece.name"), Item.model("leather_piece", 64), ItemGroup.MATERIAL, ItemRarity.COMMON);
    }
}
