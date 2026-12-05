package me.mykindos.betterpvp.champions.item.augment.override;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.charges.ChargesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.champions.item.augment.AugmentId;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import org.jetbrains.annotations.NotNull;

import java.util.Set;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.CHARGES;

/**
 * Overrides that change how many uses a skill holds (CLANS-298), driven by the augment's {@code CHARGES} value. A
 * role binds one for its augment with {@code @Provides @IntoSet SkillOverride}:
 * <ul>
 *     <li>{@link #extraCharges}: a cooldown skill with one use per cooldown gets {@code charges} uses, one coming back
 *     each cooldown ({@link SkillCharges}). Its augment declares {@code .value(CHARGES, 2)}.</li>
 *     <li>{@link #raiseChargeCap}: a skill that already keeps charges of its own (Flash, Swordsmanship, Deflection)
 *     holds {@code charges} more. Its augment declares {@code .value(CHARGES, 1)}.</li>
 * </ul>
 * Both change the skill's {@link SkillStat#CHARGES} stat for the player with the augment only.
 */
public final class ChargeOverrides {

    private ChargeOverrides() {
    }

    /**
     * @param augmentId the augment's id
     * @param charges   the charge pool
     * @param skills    the skills it gives charges to: cooldown skills whose cooldown starts on use (no delayed
     *                  cooldown, no prepared arrow, whose cooldown starts on the shot)
     * @return the override giving each skill the augment's {@code charges} uses in all
     */
    public static @NotNull SkillOverride extraCharges(@NotNull AugmentId augmentId, @NotNull SkillCharges charges,
                                                      @NotNull Skill... skills) {
        final Set<Skill> targets = Set.of(skills);
        return SkillOverride.wrapping(augmentId,
                        skill -> targets.contains(skill) && skill instanceof CooldownSkill cooldown
                                && !cooldown.isDelayedSkill() && !(skill instanceof PreparedArrowSkill),
                        (base, tier) -> new ChargesInteraction<>(base, charges))
                .withStats((player, skill, stat, tier) -> stat == SkillStat.CHARGES
                        ? SkillStatModification.flat(tier.value(CHARGES) - 1)
                        : SkillStatModification.NONE);
    }

    /**
     * @param augmentId the augment's id
     * @param skills    the skills whose charges it raises; each must read its maximum through
     *                  {@link SkillStat#CHARGES}
     * @return the override adding the augment's {@code charges} to each skill's maximum, its behaviour unchanged
     */
    public static @NotNull SkillOverride raiseChargeCap(@NotNull AugmentId augmentId, @NotNull Skill... skills) {
        final Set<Skill> targets = Set.of(skills);
        return SkillOverride.of(augmentId, targets::contains, (base, tier) -> base)
                .withStats(SkillOverride.StatChange.flat(SkillStat.CHARGES, CHARGES));
    }
}
