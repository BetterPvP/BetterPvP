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
 * @param key      the value's name and format, shared with the override that reads it
 * @param defaults the default for each tier, or one default for all of them
 */
public record AugmentValue(@NotNull AugmentValueKey key, @NotNull List<Double> defaults) {

    public AugmentValue {
        Preconditions.checkArgument(!defaults.isEmpty(), "Value %s has no default", key.name());
        defaults = List.copyOf(defaults);
    }

    /**
     * @param key     the value's name and format
     * @param perTier the default for each tier, or one default for all of them
     */
    public static AugmentValue of(@NotNull AugmentValueKey key, double... perTier) {
        return new AugmentValue(key, Arrays.stream(perTier).boxed().toList());
    }

    /**
     * @return the config key of this value, in kebab case
     */
    public @NotNull String name() {
        return key.name();
    }

    /**
     * @return how the value is shown in lore. A multiplier's description says which way the change goes ("increases
     * … by", "reduced by"), so a multiplier keeps to the side of 1 its defaults are on: see {@link #accepts(double)}.
     */
    public @NotNull Format format() {
        return key.format();
    }

    /**
     * @param tier the tier, from 1
     * @return the default of this value at {@code tier}
     */
    public double defaultAt(int tier) {
        return defaults.size() == 1 ? defaults.getFirst() : defaults.get(tier - 1);
    }

    /**
     * Whether {@code value} can be configured for this value. A multiplier's description is worded for one direction,
     * so it only takes values on the same side of 1 as its defaults: a radius multiplier described as "increases the
     * radius by" can't be set to shrink it. Every other value takes anything.
     *
     * @param value the configured value
     * @return true if the lore stays right with {@code value}
     */
    public boolean accepts(double value) {
        if (format() != Format.MULTIPLIER) {
            return true;
        }
        final double sign = Math.signum(defaults.getFirst() - 1);
        return Math.signum(value - 1) == sign;
    }

    /**
     * @return {@code value} as shown in lore, in the colour of a lore value
     */
    public @NotNull Component render(double value) {
        return Component.text(format().text(value), NamedTextColor.GREEN);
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
        MULTIPLIER("", "%", 100);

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
         * stacked reduction such as {@code 1 − 0.8²} reads as 36% rather than 35.99999999999999%. A multiplier is
         * written as the size of its change, with no sign: both {@code 1.5} and {@code 0.5} read as 50%, and the
         * sentence around it says which way it goes.
         */
        public String text(double value) {
            final double shown = this == MULTIPLIER ? Math.abs(value - 1) : value;
            final BigDecimal scaled = BigDecimal.valueOf(shown).multiply(BigDecimal.valueOf(scale))
                    .setScale(2, RoundingMode.HALF_UP);
            return prefix + scaled.stripTrailingZeros().toPlainString() + suffix;
        }

        /**
         * @return {@code value} written as {@link #text(double)} does, but with the sign of a multiplier's change in
         * front ({@code 1.5} reads as +50%, {@code 0.65} as -35%), for places with no sentence to say which way it
         * goes, such as the tier lines
         */
        public String signedText(double value) {
            if (this != MULTIPLIER || value == 1) {
                return text(value);
            }
            return (value > 1 ? "+" : "-") + text(value);
        }
    }
}
