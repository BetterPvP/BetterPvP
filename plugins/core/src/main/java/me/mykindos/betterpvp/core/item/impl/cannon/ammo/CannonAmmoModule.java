package me.mykindos.betterpvp.core.item.impl.cannon.ammo;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;

/**
 * Every kind of cannon ammo. A new ammo type is added here, and {@code CannonAmmoModuleTest} fails until it is.
 */
@Module
public interface CannonAmmoModule {

    @Binds
    @IntoSet
    CannonAmmo clusterShell(ClusterShell shell);

    @Binds
    @IntoSet
    CannonAmmo explosiveShell(ExplosiveShell shell);

}
