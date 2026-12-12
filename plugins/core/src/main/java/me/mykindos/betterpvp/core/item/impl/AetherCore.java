package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:aether_core")
public class AetherCore extends BaseItem {

    @Inject
    AetherCore() {
        super(translatableName("core.item.aether-core.name"), Item.model("aether_core", 1), ItemGroup.MATERIAL, ItemRarity.LEGENDARY);
    }
}
