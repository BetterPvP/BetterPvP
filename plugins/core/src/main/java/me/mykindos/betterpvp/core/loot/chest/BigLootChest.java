package me.mykindos.betterpvp.core.loot.chest;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;

public final class BigLootChest extends LootChest {

    public BigLootChest(Provider<LootChestManager> manager) {
        this(manager, "bpvp_loot_chest");
    }

    public BigLootChest(Provider<LootChestManager> manager, String model) {
        super(manager, model, ChestShow.CAPTAIN, new SoundEffect("betterpvp", "prop.loot_chest.captain_chest_item"), 30, 10);
    }
}
