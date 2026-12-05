package me.mykindos.betterpvp.champions.item.augment;

import com.google.common.base.Preconditions;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import org.jetbrains.annotations.NotNull;

/**
 * Names one tunable number of an augment, such as Bellow's {@code radius-multiplier}. The catalogue declares an
 * augment's values with these keys ({@link SkillAugment.Builder#value}) and its override reads them back with the same
 * ones ({@link SkillAugmentTier#value}), so both sides share one declaration. The shared keys are in
 * {@link AugmentValueKeys}.
 *
 * @param name   the value's name in {@code augments.yml} and in its translation key, in kebab case
 * @param format how the value is shown in lore
 */
public record AugmentValueKey(@NotNull String name, @NotNull AugmentValue.Format format) {

    public AugmentValueKey {
        Preconditions.checkArgument(name.matches("[a-z0-9]+(-[a-z0-9]+)*"), "Value name %s is not kebab case", name);
    }

    /** A fraction shown as a percentage, so {@code 0.16} reads as 16%. */
    public static @NotNull AugmentValueKey percent(@NotNull String name) {
        return new AugmentValueKey(name, AugmentValue.Format.PERCENT);
    }

    /** A plain count or amount. */
    public static @NotNull AugmentValueKey number(@NotNull String name) {
        return new AugmentValueKey(name, AugmentValue.Format.NUMBER);
    }

    /** A time in seconds. */
    public static @NotNull AugmentValueKey seconds(@NotNull String name) {
        return new AugmentValueKey(name, AugmentValue.Format.SECONDS);
    }

    /** A distance in blocks. */
    public static @NotNull AugmentValueKey blocks(@NotNull String name) {
        return new AugmentValueKey(name, AugmentValue.Format.BLOCKS);
    }

    /** An angle in degrees. */
    public static @NotNull AugmentValueKey degrees(@NotNull String name) {
        return new AugmentValueKey(name, AugmentValue.Format.DEGREES);
    }

    /**
     * A factor something is multiplied by, written as the size of the change it makes: {@code 1.5} reads as 50% and
     * {@code 0.65} as 35%. See {@link AugmentValue#accepts(double)}.
     */
    public static @NotNull AugmentValueKey multiplier(@NotNull String name) {
        return new AugmentValueKey(name, AugmentValue.Format.MULTIPLIER);
    }

    /**
     * @return the percentage a {@link AugmentKind#STAT stat augment} raises {@code stat} by, such as
     * {@code damage-increase}; see {@link AugmentStatModifier}
     */
    public static @NotNull AugmentValueKey increase(@NotNull SkillStat stat) {
        return percent(stat.getKey() + "-increase");
    }

    /**
     * @return the percentage a {@link AugmentKind#STAT stat augment} lowers {@code stat} by, such as
     * {@code cooldown-reduction}; see {@link AugmentStatModifier}
     */
    public static @NotNull AugmentValueKey reduction(@NotNull SkillStat stat) {
        return percent(stat.getKey() + "-reduction");
    }
}
