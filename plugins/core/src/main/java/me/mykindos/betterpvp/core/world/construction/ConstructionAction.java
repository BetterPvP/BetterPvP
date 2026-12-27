package me.mykindos.betterpvp.core.world.construction;

import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Optional;

/** Something a player can do to a holding's structures, each checked against the owner's permissions. */
public enum ConstructionAction {
    BUILD,
    CANCEL,
    MOVE,
    CLAIM,
    DEMOLISH,
    REPAIR;

    /** The action saved as {@code name}, or empty for one there is not. */
    public static @NotNull Optional<ConstructionAction> saved(@NotNull String name) {
        return Arrays.stream(values()).filter(action -> action.name().equals(name)).findFirst();
    }
}
