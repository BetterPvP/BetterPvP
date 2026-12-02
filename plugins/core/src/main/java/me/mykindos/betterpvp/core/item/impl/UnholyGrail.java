package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:unholy_grail")
public class UnholyGrail extends BaseItem {

    @Inject
    UnholyGrail() {
        super(translatableName("core.item.unholy-grail.name"), Item.model("unholy_grail", 1), ItemGroup.MATERIAL, ItemRarity.LEGENDARY);
    }
}
