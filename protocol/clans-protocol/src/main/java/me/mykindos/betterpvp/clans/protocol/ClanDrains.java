package me.mykindos.betterpvp.clans.protocol;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/** How an {@link ClanOp#ENERGY_DRAIN} reply carries the energy left of each clan it drained. */
public final class ClanDrains {

    private ClanDrains() {
    }

    /** @param left the energy left, by clan id */
    public static @NotNull String encode(@NotNull Map<Long, Integer> left) {
        return left.entrySet().stream()
                .map(entry -> entry.getKey() + ":" + entry.getValue())
                .collect(Collectors.joining(","));
    }

    /** @return the energy left, by clan id, and nothing for an empty or missing value */
    public static @NotNull Map<Long, Integer> decode(@Nullable String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return Map.of();
        }
        return Arrays.stream(encoded.split(","))
                .map(entry -> entry.split(":", 2))
                .collect(Collectors.toUnmodifiableMap(entry -> Long.parseLong(entry[0]),
                        entry -> Integer.parseInt(entry[1])));
    }
}
