package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:runic_plate")
public class RunicPlate extends BaseItem {

    @Inject
    RunicPlate() {
        super(translatableName("core.item.runic-plate.name"), Item.model("runic_plate", 16), ItemGroup.MATERIAL, ItemRarity.UNCOMMON);
    }
}
