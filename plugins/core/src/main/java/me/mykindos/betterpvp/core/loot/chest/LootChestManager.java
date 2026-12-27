package me.mykindos.betterpvp.core.loot.chest;

import dev.brauw.golem.api.ShownModel;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.models.Models;
import org.bukkit.Location;

import java.util.HashMap;
import java.util.Map;

/** The loot chests that stand somewhere and wait to be opened. */
@Singleton
public class LootChestManager {

    private final Models models;
    private final Map<ShownModel, Runnable> closed = new HashMap<>();

    @Inject
    LootChestManager(Models models) {
        this.models = models;
    }

    ShownModel place(String model, Location at) {
        final ShownModel chest = models.place(model, at);
        chest.setClickable(true);
        return chest;
    }

    void whenOpened(ShownModel chest, Runnable action) {
        closed.put(chest, action);
    }

    /** Opens it if it is a loot chest that nobody opened yet. */
    void open(ShownModel chest) {
        final Runnable action = closed.remove(chest);
        if (action != null) {
            action.run();
        }
    }

    /** Lets go of chests that went with their world. */
    void forgetRemoved() {
        closed.keySet().removeIf(ShownModel::isRemoved);
    }
}
