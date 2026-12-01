package me.mykindos.betterpvp.core.sound;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.sound.listeners.SoundPropertyListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Sound tracks and ambient sound played to players.
 */
public final class SoundFeature implements Feature {

    private final SoundManager soundManager;
    private final SoundPropertyListener propertyListener;

    @Inject
    SoundFeature(SoundManager soundManager, SoundPropertyListener propertyListener) {
        this.soundManager = soundManager;
        this.propertyListener = propertyListener;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(propertyListener);
    }

    @Override
    public void disable() {
        soundManager.shutdown();
    }
}
