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
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import org.jetbrains.annotations.NotNull;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.CHARGES;

/**
 * Overrides that change how many uses a skill holds (CLANS-298), driven by the augment's {@code CHARGES} value. A
 * role binds one for its augment with {@code @Provides @IntoSet SkillOverride}, and the augment says which skills it
 * rewrites:
 * <ul>
 *     <li>{@link #extraCharges}: a cooldown skill with one use per cooldown gets {@code charges} uses, one coming back
 *     each cooldown ({@link SkillCharges}). Its augment declares {@code .value(CHARGES, 2)} and
 *     {@code .rewrites(ChargeOverrides::takesExtraCharges)}.</li>
 *     <li>{@link #raiseChargeCap}: a skill that already keeps charges of its own (Flash, Swordsmanship, Deflection)
 *     holds {@code charges} more. Its augment declares {@code .value(CHARGES, 1)}.</li>
 * </ul>
 * Both change the skill's {@link SkillStat#CHARGES} stat for the player with the augment only.
 */
public final class ChargeOverrides {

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
     * @param charges   the charge pool
     * @return the override giving each skill its augment rewrites the augment's {@code charges} uses in all
     */
    public static @NotNull SkillOverride extraCharges(@NotNull AugmentId augmentId, @NotNull SkillCharges charges) {
        return SkillOverride.wrapping(augmentId, (base, tier) -> new ChargesInteraction<>(base, charges))
                .withStats((player, skill, stat, tier) -> stat == SkillStat.CHARGES
                        ? SkillStatModification.flat(tier.value(CHARGES) - 1)
                        : SkillStatModification.NONE);
    }

    /**
     * @param augmentId the augment's id, whose skills each read their maximum through {@link SkillStat#CHARGES}
     * @return the override adding the augment's {@code charges} to each skill's maximum, its behaviour unchanged
     */
    public static @NotNull SkillOverride raiseChargeCap(@NotNull AugmentId augmentId) {
        return SkillOverride.of(augmentId, (base, tier) -> base)
                .withStats(SkillOverride.StatChange.flat(SkillStat.CHARGES, CHARGES));
    }
}
