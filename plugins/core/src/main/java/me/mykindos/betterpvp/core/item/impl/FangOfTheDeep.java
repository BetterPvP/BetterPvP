package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:fang_of_the_deep")
public class FangOfTheDeep extends BaseItem {

    @Inject
    FangOfTheDeep() {
        super(translatableName("core.item.fang-of-the-deep.name"), Item.model("fang_of_the_deep", 64), ItemGroup.MATERIAL, ItemRarity.EPIC);
    }
}
