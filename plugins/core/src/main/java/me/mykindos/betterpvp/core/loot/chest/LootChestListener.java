package me.mykindos.betterpvp.core.loot.chest;

import dev.brauw.golem.api.ModelClickEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

@Singleton
public class LootChestListener implements Listener {

    private final LootChestManager lootChestManager;

    @Inject
    LootChestListener(LootChestManager lootChestManager) {
        this.lootChestManager = lootChestManager;
    }

    @EventHandler(ignoreCancelled = true)
    void onClick(ModelClickEvent event) {
        if (!event.isHit()) {
            lootChestManager.open(event.getModel());
        }
    }

    @UpdateEvent(delay = 1000)
    public void forgetRemoved() {
        lootChestManager.forgetRemoved();
    }
}
