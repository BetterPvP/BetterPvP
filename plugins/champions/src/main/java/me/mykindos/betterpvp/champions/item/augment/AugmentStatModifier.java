package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModifier;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * Applies a player's {@link AugmentKind#STAT stat augments} to their skills' numbers (CLANS-217), such as Swiftness
 * to cooldowns and Potency to damage.
 * <p>
 * An augment changes a stat through values keyed by the stat:
 * <ul>
 *     <li>{@link AugmentValueKey#increase}, such as {@code damage-increase}: added up over every copy, then multiplied
 *     once, {@code × (1 + Σ increase)};</li>
 *     <li>{@link AugmentValueKey#reduction}, such as {@code cooldown-reduction}: each copy multiplies separately,
 *     {@code × Π (1 − reduction)}.</li>
 * </ul>
 * One augment may carry several such values, so a trade-off augment (more duration, less damage) needs no code. The
 * values per tier come from {@code augments.yml}. {@link me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService}
 * applies the stat's floor afterwards.
 * <p>
 * Only stat augments count here. A behaviour override's own multipliers (Multishot's cooldown, Meteor's damage) are
 * the override's to apply (CLANS-219).
 */
@Singleton
public class AugmentStatModifier implements SkillStatModifier {

    private static final Map<SkillStat, AugmentValueKey> INCREASES = new EnumMap<>(SkillStat.class);
    private static final Map<SkillStat, AugmentValueKey> REDUCTIONS = new EnumMap<>(SkillStat.class);

    static {
        for (SkillStat stat : SkillStat.values()) {
            INCREASES.put(stat, AugmentValueKey.increase(stat));
            REDUCTIONS.put(stat, AugmentValueKey.reduction(stat));
        }
    }

    private final Provider<AugmentResolver> resolver;

    /**
     * @param resolver read lazily, because the resolver hangs off the skill engine that this modifier feeds
     */
    @Inject
    public AugmentStatModifier(Provider<AugmentResolver> resolver) {
        this.resolver = resolver;
    }

    @Override
    public SkillStatModification getModification(Player player, Skill skill, SkillStat stat) {
        final AugmentContext augments = resolver.get().getAugments(player, skill);
        if (augments.isEmpty()) {
            return SkillStatModification.NONE;
        }
        return modification(augments, stat);
    }

    /**
     * @return how the stat augments of {@code augments} change {@code stat}, {@link SkillStatModification#NONE} if
     * none of them touches it
     */
    public static @NotNull SkillStatModification modification(@NotNull AugmentContext augments, @NotNull SkillStat stat) {
        final AugmentValueKey increaseKey = INCREASES.get(stat);
        final AugmentValueKey reductionKey = REDUCTIONS.get(stat);
        double increase = 0;
        double multiplier = 1;
        for (AugmentContext.ActiveAugment active : augments.augments()) {
            if (active.augment().getKind() != AugmentKind.STAT) {
                continue;
            }
            if (active.hasValue(increaseKey)) {
                increase += active.value(increaseKey) * active.copies();
            }
            if (active.hasValue(reductionKey)) {
                // A reduction past 100% takes the value to 0 (then the floor), never below
                multiplier *= Math.pow(Math.max(0, 1 - active.value(reductionKey)), active.copies());
            }
        }
        if (increase == 0 && multiplier == 1) {
            return SkillStatModification.NONE;
        }
        return new SkillStatModification(0, increase, multiplier);
    }

    /**
     * The combined size of one stat value over {@code augments}, as {@link #modification} applies it: an increase as
     * the summed fraction, a reduction as {@code 1 − Π (1 − reduction)}. Lore uses it to show copies' stacked effect.
     *
     * @param key an increase or reduction value, such as {@link AugmentValueKeys#COOLDOWN_REDUCTION}
     * @return the stacked value, or null if {@code key} is no stat's increase or reduction
     */
    public static @Nullable Double stackedValue(@NotNull AugmentContext augments, @NotNull AugmentValueKey key) {
        for (SkillStat stat : SkillStat.values()) {
            if (INCREASES.get(stat).equals(key)) {
                return modification(augments, stat).increase();
            }
            if (REDUCTIONS.get(stat).equals(key)) {
                return 1 - modification(augments, stat).multiplier();
            }
        }
        return null;
    }

}
