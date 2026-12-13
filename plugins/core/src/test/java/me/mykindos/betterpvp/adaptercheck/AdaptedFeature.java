package me.mykindos.betterpvp.adaptercheck;

import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * A feature with an adapter, which is where one belongs, so the adapter check leaves it alone.
 */
@PluginAdapter("Nothing")
public final class AdaptedFeature implements Feature {
}
