package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:shadow_quill")
public class ShadowQuill extends BaseItem {

    @Inject
    ShadowQuill() {
        super(translatableName("core.item.shadow-quill.name"), Item.model("shadow_quill", 64), ItemGroup.MATERIAL, ItemRarity.RARE);
    }
}
