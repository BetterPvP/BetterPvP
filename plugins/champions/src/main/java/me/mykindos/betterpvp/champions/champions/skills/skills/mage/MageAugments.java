package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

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
 * The Mage's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link MageOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
@Module
public interface MageAugments {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> mageAugments() {
        return Set.copyOf(List.of(
                SkillAugment.builder("meteor", "Meteor", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.MAGE, "Fire Blast", SkillType.AXE)
                        .value(blocks("range", 30))
                        .value(seconds("delay", 1))
                        .value(multiplier("radius-multiplier", 1.5))
                        .value(percent("damage-increase", 0.25))
                        .weights(6, 10).build(),
                SkillAugment.builder("glacial-wall", "Glacial Wall", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(2).skill(Role.MAGE, "Ice Prison", SkillType.AXE)
                        .value(blocks("width", 7))
                        .value(blocks("height", 3))
                        .weights(20, 20).build(),
                // Mage third wave (CLANS-303)
                SkillAugment.builder("ball-lightning", "Ball Lightning", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.MAGE, "Lightning Orb", SkillType.AXE)
                        .value(seconds("hover", 2))
                        .value(seconds("pulse", 0.5))
                        .value(blocks("radius", 3))
                        .value(percent("damage", 0.25))
                        .weights(3, 3).build(),
                SkillAugment.builder("permafrost", "Permafrost", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.MAGE, "Arctic Armour", SkillType.PASSIVE_A)
                        .value(number("levels", 1))
                        .weights(8, 8).build(),
                SkillAugment.builder("whiteout", "Whiteout", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.MAGE, "Blizzard", SkillType.SWORD)
                        .value(seconds("exposure", 2))
                        .value(seconds("stun", 1))
                        .weights(8, 8).build()
        ));
    }
}
