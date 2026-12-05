package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.champions.item.augment.AugmentKind;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.List;
import java.util.Set;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.degrees;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.number;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.percent;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.seconds;
import static me.mykindos.betterpvp.core.item.ItemRarity.LEGENDARY;
import static me.mykindos.betterpvp.core.item.ItemRarity.MYTHICAL;

/**
 * The Assassin's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link AssassinOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
@Module
public interface AssassinAugments {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> assassinAugments() {
        return Set.copyOf(List.of(
                SkillAugment.builder("shadowstep", "Shadowstep", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Blink", SkillType.AXE)
                        .value(seconds("cooldown-increase", 2))
                        .weights(6, 10).build(),
                SkillAugment.builder("ambush", "Ambush", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(2).skill(Role.ASSASSIN, "Backstab", SkillType.PASSIVE_B)
                        .value(degrees("arc", 180))
                        .weights(20, 20).build(),
                // Second wave: Assassin (CLANS-299)
                SkillAugment.builder("twin-edge", "Twin Edge", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Sever", SkillType.SWORD)
                        .value(number("charges", 2))
                        .weights(10, 10).build(),
                SkillAugment.builder("frenzy", "Frenzy", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Slash", SkillType.SWORD)
                        .weights(10, 10).build(),
                SkillAugment.builder("bounding", "Bounding", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Leap", SkillType.AXE)
                        .value(number("charges", 3))
                        .weights(10, 10).build(),
                SkillAugment.builder("springheel", "Springheel", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Leap", SkillType.AXE)
                        .value(percent("velocity-increase", 0.50))
                        .weights(10, 10).build(),
                SkillAugment.builder("second-chance", "Second Chance", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Recall", SkillType.PASSIVE_A)
                        .value(number("charges", 2))
                        .weights(10, 10).build(),
                SkillAugment.builder("rewind", "Rewind", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.ASSASSIN, "Recall", SkillType.PASSIVE_A)
                        .weights(2, 2).build(),
                SkillAugment.builder("vanishing-act", "Vanishing Act", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.ASSASSIN, "Smoke Bomb", SkillType.PASSIVE_A)
                        .weights(2, 2).build()
        ));
    }
}
