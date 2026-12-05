package me.mykindos.betterpvp.champions.item.augment;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.SkillTag;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.blocks;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.degrees;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.multiplier;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.number;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.percent;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.seconds;
import static me.mykindos.betterpvp.core.item.ItemRarity.COMMON;
import static me.mykindos.betterpvp.core.item.ItemRarity.EPIC;
import static me.mykindos.betterpvp.core.item.ItemRarity.LEGENDARY;
import static me.mykindos.betterpvp.core.item.ItemRarity.UNCOMMON;

/**
 * The augments that work on any class's skills: level, stat and generic behaviour overrides. Each class contributes
 * its skill-specific augments from its own {@code <Class>Augments} module, and {@link SkillAugmentRegistry} registers
 * them all. The values here are defaults; the live ones come from {@code augments.yml}. {@code docs/augments.md}
 * lists the whole catalogue.
 * <p>
 * Behaviour overrides have one tier: what used to be their top tier, at its rarity. Those cut down from several tiers
 * say how many they had, so crystals and sockets saved at an old tier still load.
 */
@Module
public interface GenericAugments {

    /** A skill Echo can recast: one with a cooldown that is not a toggle, a channel or a movement skill. */
    Predicate<IChampionsSkill> ECHOABLE = skill -> skill instanceof CooldownSkill
            && !(skill instanceof ToggledSkill)
            && !(skill instanceof ChannelledSkill)
            && !skill.hasSkillTag(SkillTag.MOVEMENT);

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> genericAugments() {
        return Set.copyOf(List.of(
                // Level augments
                SkillAugment.builder("sword-mastery", "Sword Mastery", AugmentKind.LEVEL, UNCOMMON, 2)
                        .target(AugmentTarget.SWORD).value(number("levels", 1, 2)).weights(60, 60).build(),
                SkillAugment.builder("axe-mastery", "Axe Mastery", AugmentKind.LEVEL, UNCOMMON, 2)
                        .target(AugmentTarget.AXE).value(number("levels", 1, 2)).weights(60, 60).build(),
                SkillAugment.builder("bow-mastery", "Bow Mastery", AugmentKind.LEVEL, UNCOMMON, 2)
                        .target(AugmentTarget.BOW).value(number("levels", 1, 2)).weights(60, 60).build(),
                SkillAugment.builder("passive-mastery", "Passive Mastery", AugmentKind.LEVEL, EPIC, 1)
                        .target(AugmentTarget.PASSIVE).value(number("levels", 1)).weights(25, 30).build(),

                // Stat augments
                SkillAugment.builder("swiftness", "Swiftness", AugmentKind.STAT, COMMON, 4)
                        .target(AugmentTarget.ANY).value(percent("cooldown-reduction", 0.08, 0.12, 0.16, 0.20))
                        .weights(90, 80).build(),
                SkillAugment.builder("efficiency", "Efficiency", AugmentKind.STAT, COMMON, 4)
                        .target(AugmentTarget.ANY).value(percent("energy-reduction", 0.10, 0.15, 0.20, 0.25))
                        .weights(90, 80).build(),
                SkillAugment.builder("potency", "Potency", AugmentKind.STAT, UNCOMMON, 3)
                        .target(AugmentTarget.ANY).value(percent("damage-increase", 0.06, 0.10, 0.15))
                        .weights(80, 75).build(),
                SkillAugment.builder("persistence", "Persistence", AugmentKind.STAT, COMMON, 3)
                        .target(AugmentTarget.ANY).value(percent("duration-increase", 0.10, 0.20, 0.30))
                        .weights(80, 75).build(),
                SkillAugment.builder("expanse", "Expanse", AugmentKind.STAT, COMMON, 3)
                        .target(AugmentTarget.ANY).requires(SkillTag.AREA)
                        .value(percent("radius-increase", 0.10, 0.15, 0.20)).weights(70, 65).build(),

                // Generic behaviour overrides
                SkillAugment.builder("multishot", "Multishot", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                        .value(number("projectiles", 3))
                        .value(degrees("spread", 15))
                        .value(percent("damage", 0.70))
                        .value(multiplier("cooldown-multiplier", 1.2))
                        .weights(30, 35).build(),
                SkillAugment.builder("pierce", "Pierce", AugmentKind.GENERIC_OVERRIDE, EPIC, 1)
                        .formerTiers(2).target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                        .value(number("pierces", 2))
                        .value(percent("damage", 0.80))
                        .weights(35, 40).build(),
                SkillAugment.builder("chain", "Chain", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                        .value(number("jumps", 3))
                        .value(blocks("range", 6))
                        .value(percent("strength", 0.70))
                        .weights(30, 35).build(),
                SkillAugment.builder("echo", "Echo", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(2).target(AugmentTarget.ACTIVE)
                        .requires(ECHOABLE, "champions.augment.requirement.echoable")
                        .value(seconds("delay", 1))
                        .value(percent("strength", 0.60))
                        .value(multiplier("cooldown-multiplier", 1.25))
                        .weights(15, 20).build(),
                SkillAugment.builder("concentrated", "Concentrated", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).target(AugmentTarget.ACTIVE).requires(SkillTag.AREA)
                        .value(multiplier("radius-multiplier", 0.65))
                        .value(percent("strength-increase", 0.45))
                        .weights(35, 40).build()
        ));
    }
}
