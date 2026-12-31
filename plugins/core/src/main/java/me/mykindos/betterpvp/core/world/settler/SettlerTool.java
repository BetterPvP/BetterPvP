package me.mykindos.betterpvp.core.world.settler;

import lombok.Value;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

/** Something a settler holds while it works. */
@Value
public class SettlerTool {

    /** The item model shown in its hand. */
    @NotNull NamespacedKey item;
    /** Played while it works with this. */
    @NotNull String workAnimation;
}
