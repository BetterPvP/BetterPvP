package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * A behaviour override augment's own numbers (CLANS-220), such as Multishot's ×1.2 cooldown or Shadowstep's +2 s:
 * how it changes a skill's stats for the player whose skill it rewrites, after the stat augments (see Stacking in
 * {@code docs/SKILL_AUGMENTS.md}). Descriptions and costs read them through the stat lookup too.
 * <p>
 * Plain data, declared on the augment with {@link SkillAugment.Builder#overrideStats}, so
 * {@link OverrideStatModifier} reads it without the override's behaviour, which is built from the skills'
 * interactions and so reads the stats this feeds.
 */
@FunctionalInterface
public interface OverrideStats {

    /** Changes nothing. */
    OverrideStats NONE = (use, stat) -> SkillStatModification.NONE;

    /**
     * @param use  where the override applies
     * @param stat the number read
     * @return the change, {@link SkillStatModification#NONE} if it doesn't touch {@code stat}
     */
    @NotNull SkillStatModification change(@NotNull Use use, @NotNull SkillStat stat);

    /**
     * An override at work on one player's skill.
     *
     * @param player the player whose skill it rewrites
     * @param skill  the skill
     * @param own    the skill's own behaviour, which the override replaces
     * @param tier   the augment tier socketed
     */
    record Use(@NotNull Player player, @NotNull Skill skill, @NotNull SkillInteractionBinding own,
               @NotNull SkillAugmentTier tier) {

        /**
         * @return the tier's value {@code key}
         */
        public double value(@NotNull AugmentValueKey key) {
            return tier.value(key);
        }
    }

    /**
     * @return a change that multiplies the one stat by the augment's value {@code key}
     */
    static @NotNull OverrideStats multiplier(@NotNull SkillStat stat, @NotNull AugmentValueKey key) {
        return (use, read) -> read == stat ? SkillStatModification.multiplier(use.value(key)) : SkillStatModification.NONE;
    }

    /**
     * @return a change that adds the augment's value {@code key} to the one stat
     */
    static @NotNull OverrideStats flat(@NotNull SkillStat stat, @NotNull AugmentValueKey key) {
        return (use, read) -> read == stat ? SkillStatModification.flat(use.value(key)) : SkillStatModification.NONE;
    }

    /**
     * @return this change followed by {@code other}
     */
    default @NotNull OverrideStats and(@NotNull OverrideStats other) {
        return (use, stat) -> change(use, stat).and(other.change(use, stat));
    }
}
