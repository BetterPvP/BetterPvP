package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:void_sphere")
public class VoidSphere extends BaseItem {

    @Inject
    VoidSphere() {
        super(translatableName("core.item.void-sphere.name"), Item.model("void_sphere", 64), ItemGroup.MATERIAL, ItemRarity.EPIC);
    }
}
