package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.champions.item.augment.AugmentKind;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.List;
import java.util.Set;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.blocks;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.multiplier;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.number;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.percent;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.seconds;
import static me.mykindos.betterpvp.core.item.ItemRarity.EPIC;
import static me.mykindos.betterpvp.core.item.ItemRarity.LEGENDARY;
import static me.mykindos.betterpvp.core.item.ItemRarity.MYTHICAL;

/**
 * The Knight's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link KnightOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
@Module
public interface KnightAugments {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> knightAugments() {
        return Set.copyOf(List.of(
                SkillAugment.builder("juggernaut", "Juggernaut", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, "Bulls Charge", SkillType.AXE)
                        .value(seconds("carry", 2))
                        .value(seconds("stun", 1))
                        .weights(6, 10).build(),
                SkillAugment.builder("boomerang", "Boomerang", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).skill(Role.KNIGHT, "Magnetic Axe", SkillType.AXE)
                        .value(percent("damage", 0.90))
                        .weights(20, 20).build(),
                // Knight second wave (CLANS-300)
                SkillAugment.builder("shockwave", "Shockwave", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, "Hilt Smash", SkillType.SWORD)
                        .value(blocks("radius", 3))
                        .value(percent("damage", 0.50))
                        .weights(10, 12).build(),
                SkillAugment.builder("overcharge", "Overcharge", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, "Swordsmanship", SkillType.PASSIVE_A).orSkill("Deflection")
                        .value(number("charges", 1))
                        .weights(10, 12).build(),
                // Knight third wave (CLANS-305)
                SkillAugment.builder("counterstrike", "Counterstrike", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.KNIGHT, "Riposte", SkillType.SWORD)
                        .weights(3, 3).build(),
                SkillAugment.builder("phalanx", "Phalanx", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.KNIGHT, "Defensive Stance", SkillType.SWORD)
                        .value(percent("damage-reduction", 0.30))
                        .value(blocks("range", 4))
                        .weights(3, 3).build(),
                SkillAugment.builder("bash", "Bash", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, "Shield Smash", SkillType.AXE)
                        .value(seconds("stun", 1))
                        .weights(8, 8).build(),
                SkillAugment.builder("iron-will", "Iron Will", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.KNIGHT, "Fortitude", SkillType.PASSIVE_B)
                        .value(percent("health-threshold", 0.30))
                        .value(multiplier("heal-multiplier", 2))
                        .weights(8, 8).build()
        ));
    }
}
