package me.mykindos.betterpvp.champions.item.augment;

import org.jetbrains.annotations.NotNull;

/**
 * Where augments read their tunable values from: Champions' {@code augments.yml}. A missing value is saved with its
 * default.
 */
@FunctionalInterface
public interface AugmentConfig {

    /**
     * @param path         the path of the value, such as {@code swiftness.tiers.2.cooldown-reduction}
     * @param defaultValue the value to use and save when none is set
     * @param type         the type of the value
     * @return the value at {@code path}
     */
    <T> @NotNull T get(@NotNull String path, @NotNull T defaultValue, @NotNull Class<T> type);
}
