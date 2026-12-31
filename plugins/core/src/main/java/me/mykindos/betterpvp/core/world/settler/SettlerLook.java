package me.mykindos.betterpvp.core.world.settler;

import lombok.Value;
import lombok.With;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** How a settler is shown: the model, another model it takes its skin from, and the animations it plays. */
@Value
public class SettlerLook {

    @NotNull String model;
    /** A blueprint whose bones replace the model's, or null to show the model as it is. */
    @With @Nullable String skin;
    @NotNull String idleAnimation;
    @NotNull String walkAnimation;
    /** Played while standing at its workplace without a tool. */
    @NotNull String workAnimation;
    double size;
    /** It works with one of these at a time. */
    @NotNull List<SettlerTool> tools;
}
