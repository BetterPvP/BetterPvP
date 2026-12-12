package me.mykindos.betterpvp.core.cutscene;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarkers;
import me.mykindos.betterpvp.core.cutscene.command.CutsceneCommand;
import me.mykindos.betterpvp.core.cutscene.signal.CutsceneSignalListener;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Cutscenes: playing them, their camera markers, the signals that move them on, checking them, and /cutscene.
 */
public final class CutscenesFeature extends BaseFeature {

    @Inject
    CutscenesFeature(CutsceneManager manager, CameraMarkers markers, CutsceneValidator validator,
                     CutsceneSignalListener signalListener, CutsceneCommand command) {
        listen(manager, markers, validator, signalListener);
        command(command);
        reload(markers);
    }
}
