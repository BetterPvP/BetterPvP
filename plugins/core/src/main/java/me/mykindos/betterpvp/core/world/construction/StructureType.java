package me.mykindos.betterpvp.core.world.construction;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.Set;

/**
 * A kind of building that can be raised. Each type is code, supplied by whatever module owns the content, while its
 * numbers come from that module's config.
 */
public interface StructureType {

    @NotNull String getId();

    @NotNull Component getDisplayName();

    /** Ids of the structure types that must already stand before this one can be built. */
    @NotNull Set<String> getRequiredStructures();

    /** A tag the build zone it goes in must carry, or null if any build zone will do. */
    @Nullable String getRequiredZoneTag();

    @NotNull StructureBuild getBuild();

    @NotNull StructureFlags getFlags();

    /** What moving it costs. Free unless the type says otherwise. */
    default @NotNull ResourceCost getMoveCost() {
        return ResourceCost.NONE;
    }

    /** How long moving it takes. Instant unless the type says otherwise. */
    default @NotNull Duration getMoveTime() {
        return Duration.ZERO;
    }

    default @NotNull ResourceCost getRepairCost() {
        return ResourceCost.NONE;
    }

    default @NotNull Duration getRepairTime() {
        return Duration.ZERO;
    }
}
