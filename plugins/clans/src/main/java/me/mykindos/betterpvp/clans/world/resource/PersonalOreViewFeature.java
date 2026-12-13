package me.mykindos.betterpvp.clans.world.resource;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Shows each player their own state of the personal ore around them.
 */
@PluginAdapter("packetevents")
public final class PersonalOreViewFeature extends BaseFeature {

    private final PersonalOreView view;

    @Inject
    PersonalOreViewFeature(PersonalOreView view) {
        this.view = view;
    }

    @Override
    public void enable() {
        view.register();
    }

}
