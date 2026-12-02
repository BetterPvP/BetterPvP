package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:magnetic_shard")
public class MagneticShard extends BaseItem {

    @Inject
    MagneticShard() {
        super(translatableName("core.item.magnetic-shard.name"), Item.model("magnetic_shard", 16), ItemGroup.MATERIAL, ItemRarity.EPIC);
    }
}
