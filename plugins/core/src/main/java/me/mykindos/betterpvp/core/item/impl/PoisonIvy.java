package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:poison_ivy")
public class PoisonIvy extends BaseItem {

    @Inject
    PoisonIvy() {
        super(translatableName("core.item.poison-ivy.name"), Item.model("poison_ivy", 64), ItemGroup.MATERIAL, ItemRarity.RARE);
    }
}
