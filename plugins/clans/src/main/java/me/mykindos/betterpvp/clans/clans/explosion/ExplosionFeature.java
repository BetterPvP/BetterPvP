package me.mykindos.betterpvp.clans.clans.explosion;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * What explosions do to clan territory, and how much each block resists them.
 */
public final class ExplosionFeature implements Feature {

    private final List<Listener> listeners;
    private final ExplosiveResistanceBootstrap resistance;

    @Inject
    ExplosionFeature(ClansExplosionListener explosionListener, ExplosiveResistanceBootstrap resistance) {
        this.listeners = List.of(explosionListener);
        this.resistance = resistance;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public void enable() {
        resistance.register();
    }

}
