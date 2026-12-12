package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:mirror_of_kalandra")
public class MirrorOfKalandra extends BaseItem {

    @Inject
    MirrorOfKalandra() {
        super(translatableName("core.item.mirror-of-kalandra.name"), Item.model("mirror_of_kalandra", 1), ItemGroup.MATERIAL, ItemRarity.MYTHICAL);
    }
}
