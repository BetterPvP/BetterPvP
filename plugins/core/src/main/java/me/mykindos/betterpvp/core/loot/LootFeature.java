package me.mykindos.betterpvp.core.loot;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.loot.command.LootCommand;
import me.mykindos.betterpvp.core.loot.listener.EntityLootController;
import me.mykindos.betterpvp.core.loot.session.LootSessionController;

/**
 * Loot tables, the loot entities drop and loot sessions, and /loot.
 */
public final class LootFeature extends BaseFeature {

    @Inject
    LootFeature(LootTableRegistry registry, EntityLootController entityLootController,
                LootSessionController sessionController, LootCommand command) {
        listen(entityLootController, sessionController);
        command(command);
        reload(registry);
    }
}
