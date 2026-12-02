package me.mykindos.betterpvp.core.cutscene;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarkers;
import me.mykindos.betterpvp.core.cutscene.command.CutsceneCommand;
import me.mykindos.betterpvp.core.cutscene.signal.CutsceneSignalListener;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Cutscenes: playing them, their camera markers, the signals that move them on, checking them, and /cutscene.
 */
public final class CutscenesFeature implements Feature {

    private final CutsceneManager manager;
    private final CameraMarkers markers;
    private final CutsceneValidator validator;
    private final CutsceneSignalListener signalListener;
    private final CutsceneCommand command;

    @Inject
    CutscenesFeature(CutsceneManager manager, CameraMarkers markers, CutsceneValidator validator,
                     CutsceneSignalListener signalListener, CutsceneCommand command) {
        this.manager = manager;
        this.markers = markers;
        this.validator = validator;
        this.signalListener = signalListener;
        this.command = command;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(manager, markers, validator, signalListener);
    }

    @Override
    public Collection<Command> commands() {
        return List.of(command);
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return List.of(markers);
    }
}
