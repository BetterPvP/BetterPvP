package me.mykindos.betterpvp.progression.profession.skill.mining.gildeddiscovery;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;

@BPvPListener
@Singleton
public class GildedDiscoveryListener implements Listener {

    private final GildedDiscovery skill;

    @Inject
    GildedDiscoveryListener(GildedDiscovery skill) {
        this.skill = skill;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockDropItemEvent event) {
        if (skill.getSkillLevel(event.getPlayer()) <= 0) return;
        skill.onBlockBreak(event);
    }
}
