package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:storm_in_a_bottle")
public class StormInABottle extends BaseItem {

    @Inject
    StormInABottle() {
        super(translatableName("core.item.storm-in-a-bottle.name"), Item.model("storm_in_a_bottle"), ItemGroup.MATERIAL, ItemRarity.MYTHICAL);
    }

}

