package me.mykindos.betterpvp.champions.item.augment;

import org.jetbrains.annotations.NotNull;

/**
 * Builds the override stat modifier for tests outside its package.
 */
public final class TestOverrideStats {

    private TestOverrideStats() {
    }

    public static @NotNull OverrideStatModifier of(@NotNull AugmentSkillOverrides overrides) {
        return new OverrideStatModifier(overrides.choice());
    }
}
