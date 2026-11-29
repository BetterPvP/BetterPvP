package me.mykindos.betterpvp.clans.world.props;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * Props placed from Mapper markers in every world.
 */
@PluginAdapter("Mapper")
public final class PropsFeature implements Feature {

    private final WorldProps props;

    @Inject
    PropsFeature(WorldProps props) {
        this.props = props;
    }

    @Override
    public void enable() {
        props.register();
    }

}
