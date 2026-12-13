package me.mykindos.betterpvp.core.tracking;

import me.mykindos.betterpvp.core.config.FixedConfig;

/** Activity tracking set up for tests outside its package. */
public final class TestActivity {

    /** Heat halves each decay and under 0.6 is dropped. Presence 1, combat 2, kill 5; hotspot from 30, active from 15, quiet from 6; damage counts from 5. */
    public static final ActivityConfig SETTINGS = new ActivityConfig(0.5, 0.6, 1, 2, 5, 30, 15, 6, 5);

    private TestActivity() {
    }

    public static PlayerActivityService service() {
        return new PlayerActivityService(FixedConfig.of(SETTINGS));
    }
}
