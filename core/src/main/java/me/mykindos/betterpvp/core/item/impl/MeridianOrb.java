package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:meridian_orb")
public class MeridianOrb extends BaseItem {

    @Inject
    MeridianOrb() {
        super(translatableName("core.item.meridian-orb.name"), Item.model("meridian_orb", 16), ItemGroup.MATERIAL, ItemRarity.LEGENDARY);
    }
}
