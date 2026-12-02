package me.mykindos.betterpvp.core.supplycrate;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.supplycrate.item.CarePackageItem;
import me.mykindos.betterpvp.core.supplycrate.item.RoyalCrateItem;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Supply crates: the care package and royal crate items, and the crates they drop from the sky. Built only where
 * ModelEngine is installed.
 */
@PluginAdapter("ModelEngine")
public final class SupplyCratesFeature implements Feature {

    private final SupplyCrateListener listener;
    private final CarePackageItem carePackage;
    private final RoyalCrateItem royalCrate;

    @Inject
    SupplyCratesFeature(SupplyCrateListener listener, CarePackageItem carePackage, RoyalCrateItem royalCrate) {
        this.listener = listener;
        this.carePackage = carePackage;
        this.royalCrate = royalCrate;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(listener);
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().items(carePackage, royalCrate).build();
    }
}
