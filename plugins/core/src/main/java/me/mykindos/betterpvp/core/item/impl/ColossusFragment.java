package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:colossus_fragment")
public class ColossusFragment extends BaseItem {

    @Inject
    ColossusFragment() {
        super(translatableName("core.item.colossus-fragment.name"), Item.model("colossus_fragment", 64), ItemGroup.MATERIAL, ItemRarity.LEGENDARY);
    }
}
