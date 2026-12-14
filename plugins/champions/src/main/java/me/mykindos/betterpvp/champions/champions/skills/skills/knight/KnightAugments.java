package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BullsCharge;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.MagneticAxe;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.ShieldSmash;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Deflection;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Fortitude;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Swordsmanship;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.DefensiveStance;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.HiltSmash;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.Riposte;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.item.augment.AugmentId;
import me.mykindos.betterpvp.champions.item.augment.AugmentKind;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.OverrideStats;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.List;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.*;
import static me.mykindos.betterpvp.core.item.ItemRarity.EPIC;
import static me.mykindos.betterpvp.core.item.ItemRarity.LEGENDARY;
import static me.mykindos.betterpvp.core.item.ItemRarity.MYTHICAL;

/**
 * The Knight's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link KnightOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
public final class KnightAugments {

    // Each augment's id, shared by its entry below and the overrides bound for it
    public static final AugmentId JUGGERNAUT = AugmentId.of("juggernaut");
    public static final AugmentId BOOMERANG = AugmentId.of("boomerang");
    public static final AugmentId SHOCKWAVE = AugmentId.of("shockwave");
    public static final AugmentId OVERCHARGE = AugmentId.of("overcharge");
    public static final AugmentId COUNTERSTRIKE = AugmentId.of("counterstrike");
    public static final AugmentId PHALANX = AugmentId.of("phalanx");
    public static final AugmentId BASH = AugmentId.of("bash");
    public static final AugmentId IRON_WILL = AugmentId.of("iron-will");

    private KnightAugments() {
    }

    /**
     * @return every skill-specific Knight augment, built afresh; {@link KnightModule} binds them into the catalogue
     */
    public static List<SkillAugment> all() {
        return List.of(
                SkillAugment.builder(JUGGERNAUT, "Juggernaut", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, BullsCharge.class, SkillType.AXE)
                        .value(CARRY, 2)
                        .value(STUN, 1)
                        .rerollWeight(10).build(),
                SkillAugment.builder(BOOMERANG, "Boomerang", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).skill(Role.KNIGHT, MagneticAxe.class, SkillType.AXE)
                        .value(DAMAGE, 0.90)
                        .rerollWeight(20).build(),
                // Knight second wave (CLANS-300)
                SkillAugment.builder(SHOCKWAVE, "Shockwave", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, HiltSmash.class, SkillType.SWORD)
                        .value(RADIUS, 3)
                        .value(DAMAGE, 0.50)
                        .rerollWeight(12).build(),
                SkillAugment.builder(OVERCHARGE, "Overcharge", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, Swordsmanship.class, SkillType.PASSIVE_A).orSkill(Deflection.class)
                        .value(CHARGES, 1)
                        .overrideStats(OverrideStats.flat(SkillStat.CHARGES, CHARGES))
                        .rerollWeight(12).build(),
                // Knight third wave (CLANS-305)
                SkillAugment.builder(COUNTERSTRIKE, "Counterstrike", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.KNIGHT, Riposte.class, SkillType.SWORD)
                        .rerollWeight(3).build(),
                SkillAugment.builder(PHALANX, "Phalanx", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.KNIGHT, DefensiveStance.class, SkillType.SWORD)
                        .value(DAMAGE_REDUCTION, 0.30)
                        .value(RANGE, 4)
                        .rerollWeight(3).build(),
                SkillAugment.builder(BASH, "Bash", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, ShieldSmash.class, SkillType.AXE)
                        .value(STUN, 1)
                        .rerollWeight(8).build(),
                SkillAugment.builder(IRON_WILL, "Iron Will", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.KNIGHT, Fortitude.class, SkillType.PASSIVE_B)
                        .value(HEALTH_THRESHOLD, 0.30)
                        .value(HEAL_MULTIPLIER, 2)
                        .rerollWeight(8).build()
        );
    }
}
