package me.mykindos.betterpvp.clans.progression;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.progression.listener.ClansFishingListener;
import me.mykindos.betterpvp.clans.progression.listener.ClansTreasureListener;
import me.mykindos.betterpvp.clans.progression.listener.PlantSaplingListener;
import me.mykindos.betterpvp.clans.progression.listener.ResourceNodeGateListener;
import me.mykindos.betterpvp.clans.progression.listener.ResourceNodeProgressionListener;
import me.mykindos.betterpvp.clans.progression.perks.AggressiveRodderListener;
import me.mykindos.betterpvp.clans.progression.perks.FishingListener;
import me.mykindos.betterpvp.clans.progression.perks.MiningDetonationListener;
import me.mykindos.betterpvp.clans.progression.perks.TreeFellerListener;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.utilities.model.ConfigAccessor;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * What Progression adds to Clans: fishing and treasure in clan land, sapling planting, resource node gates and
 * progression, and the profession perks. Built only where Progression is installed.
 */
@PluginAdapter("Progression")
public final class ProgressionFeature implements Feature {

    private final Clans clans;
    private final List<Listener> listeners;

    @Inject
    ProgressionFeature(Clans clans, ClansFishingListener clansFishingListener,
                       ClansTreasureListener clansTreasureListener, PlantSaplingListener plantSaplingListener,
                       ResourceNodeGateListener resourceNodeGateListener,
                       ResourceNodeProgressionListener resourceNodeProgressionListener,
                       AggressiveRodderListener aggressiveRodderListener, FishingListener fishingListener,
                       MiningDetonationListener miningDetonationListener, TreeFellerListener treeFellerListener) {
        this.clans = clans;
        this.listeners = List.of(clansFishingListener, clansTreasureListener, plantSaplingListener,
                resourceNodeGateListener, resourceNodeProgressionListener, aggressiveRodderListener, fishingListener,
                miningDetonationListener, treeFellerListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public void enable() {
        for (Listener listener : listeners) {
            if (listener instanceof ConfigAccessor accessor) {
                accessor.loadConfig(clans.getConfig());
            }
        }
    }

}
