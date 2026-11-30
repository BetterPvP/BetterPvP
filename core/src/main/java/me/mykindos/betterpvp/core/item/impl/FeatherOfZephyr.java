package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:feather_of_zephyr")
public class FeatherOfZephyr extends BaseItem {

    @Inject
    FeatherOfZephyr() {
        super(translatableName("core.item.feather-of-zephyr.name"), Item.model("feather_of_zephyr", 64), ItemGroup.MATERIAL, ItemRarity.EPIC);
    }
}
