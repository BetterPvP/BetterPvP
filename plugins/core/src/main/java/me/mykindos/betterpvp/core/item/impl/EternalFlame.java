package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:eternal_flame")
public class EternalFlame extends BaseItem {

    @Inject
    EternalFlame() {
        super(translatableName("core.item.eternal-flame.name"), Item.model("eternal_flame", 1), ItemGroup.MATERIAL, ItemRarity.EPIC);
    }
}
