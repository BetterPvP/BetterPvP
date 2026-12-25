package me.mykindos.betterpvp.core.supplycrate;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.supplycrate.item.CarePackageItem;
import me.mykindos.betterpvp.core.supplycrate.item.RoyalCrateItem;

/**
 * Supply crates: the care package and royal crate items, and the crates they drop from the sky. Built only where
 * Golem is installed.
 */
@PluginAdapter("Golem")
public final class SupplyCratesFeature extends BaseFeature {

    @Inject
    SupplyCratesFeature(SupplyCrateListener listener, CarePackageItem carePackage, RoyalCrateItem royalCrate) {
        listen(listener);
        provide().items(carePackage, royalCrate);
    }
}
