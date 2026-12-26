package me.mykindos.betterpvp.core.scene.behavior;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Hands the script keyframes of models to the scene objects wearing them. Built only where Golem is installed.
 */
@PluginAdapter("Golem")
public final class SceneScriptsFeature extends BaseFeature {

    @Inject
    SceneScriptsFeature(ModelScriptDispatcher dispatcher) {
        listen(dispatcher);
    }
}
