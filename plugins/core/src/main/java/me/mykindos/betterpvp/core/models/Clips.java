package me.mykindos.betterpvp.core.models;

import dev.brauw.golem.api.Play;
import dev.brauw.golem.format.Animation;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.NotNull;

/**
 * Turns the way clips are written in configs and on markers into something a model can play: a clip of the model itself,
 * or one of another model as {@code model:clip}, which moves the bones the two have in common.
 */
@UtilityClass
public class Clips {

    /**
     * @param blendIn  seconds it takes to fade in
     * @param blendOut seconds it takes to fade out, once it ends or is stopped
     * @param force    whether it starts again when it already plays
     */
    public static @NotNull Play of(@NotNull String clip, double blendIn, double blendOut, double speed, boolean force) {
        return builder(clip).blendIn((float) blendIn).blendOut((float) blendOut).speed((float) speed).force(force).build();
    }

    /** A clip that repeats until it's stopped, for what a model does while it stands or walks. */
    public static @NotNull Play loop(@NotNull String clip, double blend) {
        return builder(clip).blendIn((float) blend).blendOut((float) blend).loop(Animation.Loop.LOOP).build();
    }

    /** The clip's own name, without the model it comes from. */
    public static @NotNull String name(@NotNull String clip) {
        return clip.substring(clip.indexOf(':') + 1);
    }

    private static Play.PlayBuilder builder(String clip) {
        final int separator = clip.indexOf(':');
        return Play.builder().animation(name(clip)).model(separator < 0 ? null : clip.substring(0, separator));
    }
}
