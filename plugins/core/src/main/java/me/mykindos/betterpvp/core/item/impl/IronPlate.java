package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.repair.ReinforcementComponent;

/**
 * Reinforcement consumed to repair Common-tier items on the anvil.
 */
@Singleton
@ItemKey("core:iron_plate")
public class IronPlate extends BaseItem {

    @Inject
    IronPlate() {
        super(translatableName("core.item.iron-plate.name"), Item.model("iron_plate", 64), ItemGroup.MATERIAL, ItemRarity.COMMON);
        addBaseComponent(new ReinforcementComponent(ItemRarity.COMMON));
    }
}
