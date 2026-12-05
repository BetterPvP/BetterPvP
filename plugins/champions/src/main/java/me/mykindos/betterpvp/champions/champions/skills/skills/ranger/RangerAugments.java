package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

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
 * The Ranger's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link RangerOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
@Module
public interface RangerAugments {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> rangerAugments() {
        return Set.copyOf(List.of(
                SkillAugment.builder("cluster-bomb", "Cluster Bomb", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.RANGER, "Explosive Arrow", SkillType.BOW)
                        .value(number("bomblets", 4))
                        .value(seconds("delay", 0.5))
                        .value(percent("damage", 0.40))
                        .value(multiplier("radius-multiplier", 0.5))
                        .weights(6, 10).build(),
                SkillAugment.builder("wildfire", "Wildfire", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).skill(Role.RANGER, "Napalm Arrow", SkillType.BOW)
                        .value(blocks("growth-per-second", 1))
                        .value(blocks("max-growth", 4))
                        .weights(20, 20).build(),
                // Ranger, second wave (CLANS-301)
                SkillAugment.builder("twin-gale", "Twin Gale", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.RANGER, "Wind Dagger", SkillType.SWORD)
                        .value(number("charges", 2))
                        .weights(3, 3).build(),
                SkillAugment.builder("fleetfoot", "Fleetfoot", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.RANGER, "Agility", SkillType.AXE)
                        .value(number("speed-level", 4))
                        .weights(8, 8).build(),
                SkillAugment.builder("tailwind", "Tailwind", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.RANGER, "Wind Burst", SkillType.AXE)
                        .value(number("charges", 2))
                        .weights(8, 8).build(),
                SkillAugment.builder("quickdraw", "Quickdraw", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.RANGER, "Tri-Shot", SkillType.BOW)
                        .value(seconds("cooldown-per-hit", 1))
                        .weights(8, 8).build(),
                SkillAugment.builder("volley", "Volley", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.RANGER, "Tri-Shot", SkillType.BOW)
                        .weights(3, 3).build(),
                SkillAugment.builder("double-tether", "Double Tether", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.RANGER, "Roped Arrow", SkillType.BOW)
                        .value(number("charges", 2))
                        .weights(3, 3).build()
        ));
    }
}
