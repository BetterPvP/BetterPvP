package me.mykindos.betterpvp.clans.clans.explosion;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * What explosions do to clan territory, and how much each block resists them.
 */
public final class ExplosionFeature extends BaseFeature {

    private final ExplosiveResistanceBootstrap resistance;

    @Inject
    ExplosionFeature(ClansExplosionListener explosionListener, ExplosiveResistanceBootstrap resistance) {
        listen(explosionListener);
        this.resistance = resistance;
    }

    @Override
    public void enable() {
        resistance.register();
    }

}
