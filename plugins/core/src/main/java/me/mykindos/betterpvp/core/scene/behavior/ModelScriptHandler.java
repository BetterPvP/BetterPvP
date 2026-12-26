package me.mykindos.betterpvp.core.scene.behavior;

import dev.brauw.golem.api.PlayingAnimation;
import dev.brauw.golem.api.ShownModel;

/**
 * Handles the script keyframes of one shown model.
 * <p>
 * Script keyframes should use {@code betterpvp:<script-id>} in Blockbench.
 */
public interface ModelScriptHandler {

    ShownModel getModel();

    /** Whether this handler wants a keyframe of its model. */
    default boolean acceptsScript(PlayingAnimation playing, String script) {
        return true;
    }

    void onScript(PlayingAnimation playing, String script);
}
