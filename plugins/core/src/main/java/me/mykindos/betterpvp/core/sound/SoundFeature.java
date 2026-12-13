package me.mykindos.betterpvp.core.sound;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.sound.listeners.SoundPropertyListener;

/**
 * Sound tracks and ambient sound played to players.
 */
public final class SoundFeature extends BaseFeature {

    private final SoundManager soundManager;

    @Inject
    SoundFeature(SoundManager soundManager, SoundPropertyListener propertyListener) {
        this.soundManager = soundManager;
        listen(propertyListener);
    }

    @Override
    public void disable() {
        soundManager.shutdown();
    }
}
