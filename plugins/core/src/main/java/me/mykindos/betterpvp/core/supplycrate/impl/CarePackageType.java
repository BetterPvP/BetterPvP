package me.mykindos.betterpvp.core.supplycrate.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.loot.LootTableRegistry;
import me.mykindos.betterpvp.core.supplycrate.SupplyCrateType;

@Singleton
public class CarePackageType implements SupplyCrateType {

    private final LootTableRegistry lootTableRegistry;

    @Inject
    CarePackageType(LootTableRegistry lootTableRegistry) {
        this.lootTableRegistry = lootTableRegistry;
    }

    @Override
    public String getDisplayName() {
        return "Care Package";
    }

    @Override
    public String getModelId() {
        return "green_supply_crate";
    }

    @Override
    public LootTable getLootTable() {
        return this.lootTableRegistry.loadLootTable("care_package");
    }

}
