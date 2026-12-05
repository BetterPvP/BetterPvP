package me.mykindos.betterpvp.champions.item.augment.override;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.charges.ChargesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.champions.item.augment.AugmentId;
import me.mykindos.betterpvp.champions.item.augment.OverrideStats;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import org.jetbrains.annotations.NotNull;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.CHARGES;

/**
 * Overrides that change how many uses a skill holds (CLANS-298), driven by the augment's {@code CHARGES} value. A
 * role binds one for its augment with {@code @Provides @IntoSet SkillOverride}, and the augment declares which skills
 * it rewrites and its stats with what is here:
 * <ul>
 *     <li>{@link #extraCharges}: a cooldown skill with one use per cooldown gets {@code charges} uses, one coming back
 *     each cooldown ({@link SkillCharges}). Its augment declares {@code .value(CHARGES, 2)},
 *     {@code .rewrites(ChargeOverrides::takesExtraCharges)} and {@code .overrideStats(EXTRA_CHARGES)}.</li>
 *     <li>{@link #raiseChargeCap}: a skill that already keeps charges of its own (Flash, Swordsmanship, Deflection)
 *     holds {@code charges} more. Its augment declares {@code .value(CHARGES, 1)} and a flat {@code CHARGES}
 *     stat.</li>
 * </ul>
 * Both change the skill's {@link SkillStat#CHARGES} stat for the player with the augment only.
 */
public final class ChargeOverrides {

    /** The augment's {@code charges} uses in all, as the skill's {@link SkillStat#CHARGES}: its own one and the rest. */
    public static final OverrideStats EXTRA_CHARGES = (use, stat) -> stat == SkillStat.CHARGES
            ? SkillStatModification.flat(use.value(CHARGES) - 1)
            : SkillStatModification.NONE;

    private ChargeOverrides() {
    }

    /**
     * @return whether {@link #extraCharges} can give the skill charges: a cooldown skill whose cooldown starts on use
     * (no delayed cooldown, no prepared arrow, whose cooldown starts on the shot)
     */
    public static boolean takesExtraCharges(@NotNull Skill skill, @NotNull SkillInteractionBinding own) {
        return own instanceof SkillInteraction<?> && skill instanceof CooldownSkill cooldown
                && !cooldown.isDelayedSkill() && !(skill instanceof PreparedArrowSkill);
    }

    /**
     * @param augmentId the augment's id
     * @param charges   builds the charge-paying behaviour around a skill's own
     * @return the override giving each skill its augment rewrites the augment's {@code charges} uses in all
     */
    public static @NotNull SkillOverride extraCharges(@NotNull AugmentId augmentId,
                                                      @NotNull ChargesInteraction.Factory<Skill> charges) {
        return SkillOverride.wrapping(augmentId, (base, tier) -> charges.create(base));
    }

    /**
     * @param augmentId the augment's id, whose skills each read their maximum through {@link SkillStat#CHARGES}
     * @return the override leaving each skill's behaviour as it is: only its stat adds the augment's {@code charges}
     */
    public static @NotNull SkillOverride raiseChargeCap(@NotNull AugmentId augmentId) {
        return SkillOverride.of(augmentId, (base, tier) -> base);
    }
}
