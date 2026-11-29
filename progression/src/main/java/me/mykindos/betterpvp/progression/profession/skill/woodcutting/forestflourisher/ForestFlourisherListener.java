package me.mykindos.betterpvp.progression.profession.skill.woodcutting.forestflourisher;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

@BPvPListener
@Singleton
public class ForestFlourisherListener implements Listener {

    private final ForestFlourisher attribute;

    @Inject
    ForestFlourisherListener(ForestFlourisher attribute) {
        this.attribute = attribute;
    }

    @EventHandler
    public void onPlayerPlantSapling(BlockPlaceEvent event) {
        attribute.onPlayerPlantSapling(event);
    }

    @UpdateEvent(delay = 60000L)
    public void increaseSaplingGrowthTime() {
        attribute.increaseSaplingGrowthTime();
    }

    @UpdateEvent
    public void pollBlockToBoneMeal() {
        attribute.pollBlockToBoneMeal();
    }
}
