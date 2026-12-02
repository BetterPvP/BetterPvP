package me.mykindos.betterpvp.core.scene.behavior;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * Hands ModelEngine animation script keyframes to the scene objects playing them. Built only where ModelEngine is
 * installed.
 */
@PluginAdapter("ModelEngine")
public final class SceneScriptsFeature implements Feature {

    private final ModelEngineScriptDispatcher dispatcher;

    @Inject
    SceneScriptsFeature(ModelEngineScriptDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Override
    public void enable() {
        dispatcher.load();
    }
}
