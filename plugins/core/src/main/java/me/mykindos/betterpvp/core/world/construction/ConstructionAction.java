package me.mykindos.betterpvp.core.world.construction;

import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Optional;

/** Something a player can do to a holding's structures, each checked against the owner's permissions. */
public enum ConstructionAction {
    BUILD,
    CANCEL,
    MOVE,
    ADVANCE,
    CLAIM,
    DEMOLISH,
    REPAIR;

    /** The action saved as {@code name}, or empty for one there is not. {@code UPGRADE} is an older name for an advance. */
    public static @NotNull Optional<ConstructionAction> saved(@NotNull String name) {
        return "UPGRADE".equals(name) ? Optional.of(ADVANCE)
                : Arrays.stream(values()).filter(action -> action.name().equals(name)).findFirst();
    }
}
