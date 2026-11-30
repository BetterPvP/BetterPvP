package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:torn_cloth")
public class TornCloth extends BaseItem {

    @Inject
    TornCloth() {
        super(translatableName("core.item.torn-cloth.name"), Item.model("torn_cloth", 64), ItemGroup.MATERIAL, ItemRarity.COMMON);
    }
}
