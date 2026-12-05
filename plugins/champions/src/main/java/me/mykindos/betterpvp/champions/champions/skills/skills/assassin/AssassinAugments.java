package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Blink;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Leap;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Recall;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBomb;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Sever;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Slash;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.item.augment.AugmentId;
import me.mykindos.betterpvp.champions.item.augment.AugmentKind;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.OverrideStats;
import me.mykindos.betterpvp.champions.item.augment.override.ChargeOverrides;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.List;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.*;
import static me.mykindos.betterpvp.core.item.ItemRarity.LEGENDARY;
import static me.mykindos.betterpvp.core.item.ItemRarity.MYTHICAL;

/**
 * The Assassin's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link AssassinOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
public final class AssassinAugments {

    // Each augment's id, shared by its entry below and the overrides bound for it
    public static final AugmentId SHADOWSTEP = AugmentId.of("shadowstep");
    public static final AugmentId AMBUSH = AugmentId.of("ambush");
    public static final AugmentId TWIN_EDGE = AugmentId.of("twin-edge");
    public static final AugmentId FRENZY = AugmentId.of("frenzy");
    public static final AugmentId BOUNDING = AugmentId.of("bounding");
    public static final AugmentId SPRINGHEEL = AugmentId.of("springheel");
    public static final AugmentId SECOND_CHANCE = AugmentId.of("second-chance");
    public static final AugmentId REWIND = AugmentId.of("rewind");
    public static final AugmentId VANISHING_ACT = AugmentId.of("vanishing-act");

    private AssassinAugments() {
    }

    /**
     * @return every skill-specific Assassin augment, built afresh; {@link AssassinModule} binds them into the catalogue
     */
    public static List<SkillAugment> all() {
        return List.of(
                SkillAugment.builder(SHADOWSTEP, "Shadowstep", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Blink.class, SkillType.AXE)
                        .value(COOLDOWN_INCREASE, 2)
                        .overrideStats(OverrideStats.flat(SkillStat.COOLDOWN, COOLDOWN_INCREASE))
                        .rerollWeight(10).build(),
                SkillAugment.builder(AMBUSH, "Ambush", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(2).skill(Role.ASSASSIN, Backstab.class, SkillType.PASSIVE_B)
                        .value(ARC, 180)
                        .rerollWeight(20).build(),
                // Second wave: Assassin (CLANS-299)
                SkillAugment.builder(TWIN_EDGE, "Twin Edge", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Sever.class, SkillType.SWORD)
                        .value(CHARGES, 2)
                        .rewrites(ChargeOverrides::takesExtraCharges).overrideStats(ChargeOverrides.EXTRA_CHARGES)
                        .rerollWeight(10).build(),
                SkillAugment.builder(FRENZY, "Frenzy", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Slash.class, SkillType.SWORD)
                        .rerollWeight(10).build(),
                SkillAugment.builder(BOUNDING, "Bounding", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Leap.class, SkillType.AXE)
                        .value(CHARGES, 3)
                        .rewrites(ChargeOverrides::takesExtraCharges).overrideStats(ChargeOverrides.EXTRA_CHARGES)
                        .rerollWeight(10).build(),
                SkillAugment.builder(SPRINGHEEL, "Springheel", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Leap.class, SkillType.AXE)
                        .value(VELOCITY_INCREASE, 0.50)
                        .rerollWeight(10).build(),
                SkillAugment.builder(SECOND_CHANCE, "Second Chance", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Recall.class, SkillType.PASSIVE_A)
                        .value(CHARGES, 2)
                        .rewrites(ChargeOverrides::takesExtraCharges).overrideStats(ChargeOverrides.EXTRA_CHARGES)
                        .rerollWeight(10).build(),
                SkillAugment.builder(REWIND, "Rewind", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.ASSASSIN, Recall.class, SkillType.PASSIVE_A)
                        .rerollWeight(2).build(),
                SkillAugment.builder(VANISHING_ACT, "Vanishing Act", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.ASSASSIN, SmokeBomb.class, SkillType.PASSIVE_A)
                        .rerollWeight(2).build()
        );
    }
}
