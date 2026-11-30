package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:health_potion")
public class HealthPotion extends BaseItem {

    @Inject
    HealthPotion() {
        super(translatableName("core.item.health-potion.name"), Item.model("health_potion", 1), ItemGroup.MATERIAL, ItemRarity.UNCOMMON);
    }

}
