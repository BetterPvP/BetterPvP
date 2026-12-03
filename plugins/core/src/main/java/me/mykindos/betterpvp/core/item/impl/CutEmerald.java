package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:cut_emerald")
public class CutEmerald extends BaseItem {

    @Inject
    CutEmerald() {
        super(translatableName("core.item.cut-emerald.name"), Item.model("cut_emerald", 64), ItemGroup.MATERIAL, ItemRarity.UNCOMMON);
    }
}
