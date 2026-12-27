package me.mykindos.betterpvp.core.world.construction;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.Set;

/**
 * A structure type named after its id with a capital first letter, with a free ten-minute build named
 * after its id.
 */
public final class TestStructureType implements StructureType {

    private final String id;

    public TestStructureType(@NotNull String id) {
        this.id = id;
    }

    @Override
    public @NotNull String getId() {
        return id;
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Component.text(Character.toUpperCase(id.charAt(0)) + id.substring(1));
    }

    @Override
    public @NotNull Set<String> getRequiredStructures() {
        return Set.of();
    }

    @Override
    public @Nullable String getRequiredZoneTag() {
        return null;
    }

    @Override
    public @NotNull StructureBuild getBuild() {
        return new StructureBuild(id, ResourceCost.NONE, Duration.ofMinutes(10));
    }

    @Override
    public @NotNull StructureFlags getFlags() {
        return StructureFlags.builder().build();
    }
}
