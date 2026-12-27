package me.mykindos.betterpvp.core.loot.chest;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;

public final class SmallLootChest extends LootChest {

    public SmallLootChest(Provider<LootChestManager> manager) {
        this(manager, "chest_wooden");
    }

    public SmallLootChest(Provider<LootChestManager> manager, String model) {
        super(manager, model, ChestShow.PLAIN, new SoundEffect("betterpvp", "prop.loot_chest.drop_item"), 15, 4);
    }
}
