package me.mykindos.betterpvp.core.cutscene;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * The cutscene letterbox bars: how tall each one is, in pixels, and how many ticks they take to slide in.
 */
@Value
public class CutsceneConfig {

    int letterboxTopHeight;
    int letterboxBottomHeight;
    /** How long the bars take to slide in. Zero snaps them on instantly. */
    int letterboxSlideTicks;

    public static CutsceneConfig read(ExtendedYamlConfiguration config) {
        return new CutsceneConfig(
                config.getOrSaveInt("cutscene.letterbox.topHeight", 65),
                config.getOrSaveInt("cutscene.letterbox.bottomHeight", 56),
                config.getOrSaveInt("cutscene.letterbox.slideTicks", 6));
    }

}
