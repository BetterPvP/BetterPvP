package me.mykindos.betterpvp.core.loot;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.loot.command.LootCommand;
import me.mykindos.betterpvp.core.loot.listener.EntityLootController;
import me.mykindos.betterpvp.core.loot.session.LootSessionController;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Loot tables, the loot entities drop and loot sessions, and /loot.
 */
public final class LootFeature implements Feature {

    private final LootTableRegistry registry;
    private final EntityLootController entityLootController;
    private final LootSessionController sessionController;
    private final LootCommand command;

    @Inject
    LootFeature(LootTableRegistry registry, EntityLootController entityLootController,
                LootSessionController sessionController, LootCommand command) {
        this.registry = registry;
        this.entityLootController = entityLootController;
        this.sessionController = sessionController;
        this.command = command;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(entityLootController, sessionController);
    }

    @Override
    public Collection<Command> commands() {
        return List.of(command);
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return List.of(registry);
    }
}
