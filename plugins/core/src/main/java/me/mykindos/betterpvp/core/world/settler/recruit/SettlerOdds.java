package me.mykindos.betterpvp.core.world.settler.recruit;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Value;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Random;

/** How likely each rarity and kind is for a settler turning up somewhere. Weights, not percentages. */
@Value
public class SettlerOdds {

    @Getter(AccessLevel.NONE)
    @NotNull Map<SettlerRarity, Double> rarities;
    @Getter(AccessLevel.NONE)
    @NotNull Map<SettlerKind, Double> kinds;

    public @NotNull SettlerRarity rarity(@NotNull Random random) {
        final SettlerRarity rolled = pick(rarities, random);
        return rolled == null ? SettlerRarity.COMMON : rolled;
    }

    public @NotNull SettlerKind kind(@NotNull Random random) {
        final SettlerKind rolled = pick(kinds, random);
        return rolled == null ? SettlerKind.RESIDENT : rolled;
    }

    /** One key of {@code weights}, each as likely as its weight, or null when no weight is above zero. */
    public static <T> @Nullable T pick(@NotNull Map<T, Double> weights, @NotNull Random random) {
        final double total = weights.values().stream().mapToDouble(weight -> Math.max(0, weight)).sum();
        if (total <= 0) {
            return null;
        }
        double roll = random.nextDouble() * total;
        for (Map.Entry<T, Double> entry : weights.entrySet()) {
            roll -= Math.max(0, entry.getValue());
            if (roll < 0) {
                return entry.getKey();
            }
        }
        return null;
    }
}
