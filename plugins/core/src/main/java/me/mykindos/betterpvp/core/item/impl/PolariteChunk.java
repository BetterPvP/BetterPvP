package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:polarite_chunk")
public class PolariteChunk extends BaseItem {

    @Inject
    PolariteChunk() {
        super(translatableName("core.item.polarite-chunk.name"), Item.model("polarite_chunk", 64), ItemGroup.MATERIAL, ItemRarity.EPIC);
    }
}
