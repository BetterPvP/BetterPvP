package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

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
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.number;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.percent;
import static me.mykindos.betterpvp.core.item.ItemRarity.EPIC;
import static me.mykindos.betterpvp.core.item.ItemRarity.LEGENDARY;
import static me.mykindos.betterpvp.core.item.ItemRarity.MYTHICAL;

/**
 * The Warlock's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link WarlockOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
@Module
public interface WarlockAugments {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> warlockAugments() {
        return Set.copyOf(List.of(
                SkillAugment.builder("crimson-tide", "Crimson Tide", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.WARLOCK, "Blood Sphere", SkillType.SWORD)
                        .weights(6, 10).build(),
                SkillAugment.builder("blood-pact", "Blood Pact", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .formerTiers(2).skill(Role.WARLOCK, "Bloodshed", SkillType.AXE)
                        .value(percent("damage", 0.75))
                        .weights(20, 20).build(),
                // Warlock third wave (CLANS-304)
                SkillAugment.builder("hemorrhage", "Hemorrhage", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.WARLOCK, "Leech", SkillType.SWORD)
                        .value(blocks("range", 4))
                        .weights(8, 8).build(),
                SkillAugment.builder("martyr", "Martyr", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.WARLOCK, "Blood Barrier", SkillType.AXE)
                        .weights(3, 3).build(),
                SkillAugment.builder("twin-shade", "Twin Shade", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.WARLOCK, "Clone", SkillType.AXE)
                        .value(number("charges", 2))
                        .weights(3, 3).build(),
                SkillAugment.builder("chain-of-souls", "Chain of Souls", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.WARLOCK, "Soul Bonds", SkillType.PASSIVE_A)
                        .value(number("allies", 1))
                        .weights(8, 8).build()
        ));
    }
}
