package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:alligator_scale")
public class AlligatorScale extends BaseItem {

    @Inject
    AlligatorScale() {
        super(translatableName("core.item.alligator-scale.name"), Item.model("alligator_scale", 64), ItemGroup.MATERIAL, ItemRarity.EPIC);
    }
}
