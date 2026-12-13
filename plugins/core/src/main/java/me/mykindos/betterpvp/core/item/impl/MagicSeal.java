package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;

@Singleton
@ItemKey("core:magic_seal")
public class MagicSeal extends BaseItem {

    @Inject
    MagicSeal() {
        super(translatableName("core.item.magic-seal.name"), Item.model("magic_seal"), ItemGroup.MATERIAL, ItemRarity.RARE);
    }
}
