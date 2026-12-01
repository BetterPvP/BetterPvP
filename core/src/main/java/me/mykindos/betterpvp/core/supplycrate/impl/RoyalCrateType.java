package me.mykindos.betterpvp.core.supplycrate.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.loot.LootTableRegistry;
import me.mykindos.betterpvp.core.supplycrate.SupplyCrateType;

@Singleton
public class RoyalCrateType implements SupplyCrateType {

    private final LootTableRegistry lootTableRegistry;

    @Inject
    RoyalCrateType(LootTableRegistry lootTableRegistry) {
        this.lootTableRegistry = lootTableRegistry;
    }

    @Override
    public double getSize() {
        return 2.0;
    }

    @Override
    public double getFallSpeed() {
        return 2.5f;
    }

    @Override
    public String getDisplayName() {
        return "Royal Crate";
    }

    @Override
    public String getModelId() {
        return "red_supply_crate";
    }

    @Override
    public boolean isUnique() {
        return true;
    }

    @Override
    public LootTable getLootTable() {
        return this.lootTableRegistry.loadLootTable("royal_crate");
    }
}
