package me.mykindos.betterpvp.core.block.worldedit;

import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.event.extent.EditSessionEvent;
import com.sk89q.worldedit.util.eventbus.Subscribe;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;

@Singleton
public class WorldEditSmartBlockAdapter {

    private final SmartBlockFactory factory;

    @Inject
    WorldEditSmartBlockAdapter(SmartBlockFactory factory) {
        this.factory = factory;
    }

    void register() {
        WorldEdit.getInstance().getEventBus().register(this);
    }

    void unregister() {
        WorldEdit.getInstance().getEventBus().unregister(this);
    }

    // This is a hook to disable smart blocks changes in WorldEdit.
    @Subscribe
    public void onEditSession(EditSessionEvent event) {
        // World world = BukkitAdapter.adapt(event.getWorld());
        //event.setExtent(new SmartBlockExtent(event.getExtent(), world, factory));
    }

}
