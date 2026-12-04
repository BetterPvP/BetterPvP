package me.mykindos.betterpvp.champions.item.augment;

import com.google.common.base.Preconditions;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;

/**
 * One tunable number of a {@link SkillAugment}, with a default for each tier. A single default is used for every
 * tier. The live values are read from config by {@link SkillAugment#load(AugmentConfig)}.
 *
 * @param name     the config key of this value, in kebab case
 * @param format   how the value is shown in lore
 * @param defaults the default for each tier, or one default for all of them
 */
public record AugmentValue(@NotNull String name, @NotNull Format format, @NotNull List<Double> defaults) {

    public AugmentValue {
        Preconditions.checkArgument(name.matches("[a-z0-9]+(-[a-z0-9]+)*"), "Value name %s is not kebab case", name);
        Preconditions.checkArgument(!defaults.isEmpty(), "Value %s has no default", name);
        defaults = List.copyOf(defaults);
    }

    /** A fraction shown as a percentage, so {@code 0.16} reads as 16%. */
    public static AugmentValue percent(String name, double... perTier) {
        return new AugmentValue(name, Format.PERCENT, box(perTier));
    }

    /** A plain count or amount. */
    public static AugmentValue number(String name, double... perTier) {
        return new AugmentValue(name, Format.NUMBER, box(perTier));
    }

    /** A time in seconds. */
    public static AugmentValue seconds(String name, double... perTier) {
        return new AugmentValue(name, Format.SECONDS, box(perTier));
    }

    /** A distance in blocks. */
    public static AugmentValue blocks(String name, double... perTier) {
        return new AugmentValue(name, Format.BLOCKS, box(perTier));
    }

    /** An angle in degrees. */
    public static AugmentValue degrees(String name, double... perTier) {
        return new AugmentValue(name, Format.DEGREES, box(perTier));
    }

    /** A factor something is multiplied by, so {@code 1.2} reads as ×1.2. */
    public static AugmentValue multiplier(String name, double... perTier) {
        return new AugmentValue(name, Format.MULTIPLIER, box(perTier));
    }

    /**
     * @param tier the tier, from 1
     * @return the default of this value at {@code tier}
     */
    public double defaultAt(int tier) {
        return defaults.size() == 1 ? defaults.getFirst() : defaults.get(tier - 1);
    }

    /**
     * @return {@code value} as shown in lore, in the colour of a lore value
     */
    public @NotNull Component render(double value) {
        return Component.text(format.text(value), NamedTextColor.GREEN);
    }

    private static List<Double> box(double[] perTier) {
        return Arrays.stream(perTier).boxed().toList();
    }

    /**
     * How a value is written in lore.
     */
    public enum Format {
        PERCENT("", "%", 100),
        NUMBER("", "", 1),
        SECONDS("", "s", 1),
        BLOCKS("", "", 1),
        DEGREES("", "°", 1),
        MULTIPLIER("×", "", 1);

        private final String prefix;
        private final String suffix;
        private final double scale;

        Format(String prefix, String suffix, double scale) {
            this.prefix = prefix;
            this.suffix = suffix;
            this.scale = scale;
        }

        /**
         * @return {@code value} written in this format, to at most two decimals and with no trailing zeros, so a
         * stacked reduction such as {@code 1 − 0.8²} reads as 36% rather than 35.99999999999999%
         */
        public String text(double value) {
            final BigDecimal scaled = BigDecimal.valueOf(value).multiply(BigDecimal.valueOf(scale))
                    .setScale(2, RoundingMode.HALF_UP);
            return prefix + scaled.stripTrailingZeros().toPlainString() + suffix;
        }
    }
}
