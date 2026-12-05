package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.List;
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
import static me.mykindos.betterpvp.core.item.ItemRarity.MYTHICAL;
import static me.mykindos.betterpvp.core.item.ItemRarity.RARE;
import static me.mykindos.betterpvp.core.item.ItemRarity.UNCOMMON;

/**
 * The augments that ship at launch, as designed in {@code docs/SKILL_AUGMENTS.md}. The values here are defaults; the
 * live ones come from {@code augments.yml}.
 * <p>
 * Behaviour overrides have one tier: what used to be their top tier, at its rarity. Those cut down from several tiers
 * say how many they had, so crystals and sockets saved at an old tier still load.
 */
public final class SkillAugments {

    /** A skill Echo can recast: one with a cooldown that is not a toggle, a channel or a movement skill. */
    private static final Predicate<IChampionsSkill> ECHOABLE = skill -> skill instanceof CooldownSkill
            && !(skill instanceof ToggledSkill)
            && !(skill instanceof ChannelledSkill)
            && !skill.hasSkillTag(SkillTag.MOVEMENT);

    /** Built once and shared: an augment is a definition that never changes. */
    private static final List<SkillAugment> LAUNCH = declare();

    private SkillAugments() {
    }

    /**
     * @return every launch augment, the same instances on every call
     */
    public static List<SkillAugment> launch() {
        return LAUNCH;
    }

    private static List<SkillAugment> declare() {
        return List.of(
                // Level augments
                SkillAugment.builder("sword-mastery", "Sword Mastery", AugmentKind.LEVEL, UNCOMMON, 2)
                        .target(AugmentTarget.SWORD).value(number("levels", 1, 2)).rerollWeight(60).build(),
                SkillAugment.builder("axe-mastery", "Axe Mastery", AugmentKind.LEVEL, UNCOMMON, 2)
                        .target(AugmentTarget.AXE).value(number("levels", 1, 2)).rerollWeight(60).build(),
                SkillAugment.builder("bow-mastery", "Bow Mastery", AugmentKind.LEVEL, UNCOMMON, 2)
                        .target(AugmentTarget.BOW).value(number("levels", 1, 2)).rerollWeight(60).build(),
                SkillAugment.builder("passive-mastery", "Passive Mastery", AugmentKind.LEVEL, EPIC, 1)
                        .target(AugmentTarget.PASSIVE).value(number("levels", 1)).rerollWeight(30).build(),

                // Stat augments
                SkillAugment.builder("swiftness", "Swiftness", AugmentKind.STAT, COMMON, 4)
                        .target(AugmentTarget.ANY).value(percent("cooldown-reduction", 0.08, 0.12, 0.16, 0.20))
                        .rerollWeight(80).build(),
                SkillAugment.builder("efficiency", "Efficiency", AugmentKind.STAT, COMMON, 4)
                        .target(AugmentTarget.ANY).value(percent("energy-reduction", 0.10, 0.15, 0.20, 0.25))
                        .rerollWeight(80).build(),
                SkillAugment.builder("potency", "Potency", AugmentKind.STAT, UNCOMMON, 3)
                        .target(AugmentTarget.ANY).value(percent("damage-increase", 0.06, 0.10, 0.15))
                        .rerollWeight(75).build(),
                SkillAugment.builder("persistence", "Persistence", AugmentKind.STAT, COMMON, 3)
                        .target(AugmentTarget.ANY).value(percent("duration-increase", 0.10, 0.20, 0.30))
                        .rerollWeight(75).build(),
                SkillAugment.builder("expanse", "Expanse", AugmentKind.STAT, COMMON, 3)
                        .target(AugmentTarget.ANY).requires(SkillTag.AREA)
                        .value(percent("radius-increase", 0.10, 0.15, 0.20)).rerollWeight(65).build(),

                // Generic behaviour overrides
                SkillAugment.builder("multishot", "Multishot", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                        .value(number("projectiles", 3))
                        .value(degrees("spread", 15))
                        .value(percent("damage", 0.70))
                        .value(multiplier("cooldown-multiplier", 1.2))
                        .rerollWeight(35).build(),
                SkillAugment.builder("pierce", "Pierce", AugmentKind.GENERIC_OVERRIDE, EPIC, 1)
                        .formerTiers(2).target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                        .value(number("pierces", 2))
                        .value(percent("damage", 0.80))
                        .rerollWeight(40).build(),
                SkillAugment.builder("chain", "Chain", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                        .value(number("jumps", 3))
                        .value(blocks("range", 6))
                        .value(percent("strength", 0.70))
                        .rerollWeight(35).build(),
                SkillAugment.builder("echo", "Echo", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(2).target(AugmentTarget.ACTIVE)
                        .requires(ECHOABLE, "champions.augment.requirement.echoable")
                        .value(seconds("delay", 1))
                        .value(percent("strength", 0.60))
                        .value(multiplier("cooldown-multiplier", 1.25))
                        .rerollWeight(20).build(),
                SkillAugment.builder("concentrated", "Concentrated", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).target(AugmentTarget.ACTIVE).requires(SkillTag.AREA)
                        .value(multiplier("radius-multiplier", 0.65))
                        .value(percent("strength-increase", 0.45))
                        .rerollWeight(40).build(),

                // Skill-specific overrides
                SkillAugment.builder("shadowstep", "Shadowstep", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Blink", SkillType.AXE)
                        .value(seconds("cooldown-increase", 2))
                        .rerollWeight(10).build(),
                SkillAugment.builder("ambush", "Ambush", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(2).skill(Role.ASSASSIN, "Backstab", SkillType.PASSIVE_B)
                        .value(degrees("arc", 180))
                        .rerollWeight(20).build(),
                SkillAugment.builder("maelstrom", "Maelstrom", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.BRUTE, "Whirlwind Sword", SkillType.SWORD)
                        .value(seconds("channel", 3))
                        .value(seconds("pulse", 0.5))
                        .value(percent("damage", 0.40))
                        .rerollWeight(10).build(),
                SkillAugment.builder("grappling-hook", "Grappling Hook", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.BRUTE, "Flesh Hook", SkillType.SWORD)
                        .rerollWeight(20).build(),
                SkillAugment.builder("juggernaut", "Juggernaut", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, "Bulls Charge", SkillType.AXE)
                        .value(seconds("carry", 2))
                        .value(seconds("stun", 1))
                        .rerollWeight(10).build(),
                SkillAugment.builder("boomerang", "Boomerang", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).skill(Role.KNIGHT, "Magnetic Axe", SkillType.AXE)
                        .value(percent("damage", 0.90))
                        .rerollWeight(20).build(),
                SkillAugment.builder("meteor", "Meteor", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.MAGE, "Fire Blast", SkillType.AXE)
                        .value(blocks("range", 30))
                        .value(seconds("delay", 1))
                        .value(multiplier("radius-multiplier", 1.5))
                        .value(percent("damage-increase", 0.25))
                        .rerollWeight(10).build(),
                SkillAugment.builder("glacial-wall", "Glacial Wall", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(2).skill(Role.MAGE, "Ice Prison", SkillType.AXE)
                        .value(blocks("width", 7))
                        .value(blocks("height", 3))
                        .rerollWeight(20).build(),
                // Mage third wave (CLANS-303)
                SkillAugment.builder("ball-lightning", "Ball Lightning", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.MAGE, "Lightning Orb", SkillType.AXE)
                        .value(seconds("hover", 2))
                        .value(seconds("pulse", 0.5))
                        .value(blocks("radius", 3))
                        .value(percent("damage", 0.25))
                        .rerollWeight(3).build(),
                SkillAugment.builder("permafrost", "Permafrost", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.MAGE, "Arctic Armour", SkillType.PASSIVE_A)
                        .value(number("levels", 1))
                        .rerollWeight(8).build(),
                SkillAugment.builder("whiteout", "Whiteout", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.MAGE, "Blizzard", SkillType.SWORD)
                        .value(seconds("exposure", 2))
                        .value(seconds("stun", 1))
                        .rerollWeight(8).build(),
                SkillAugment.builder("cluster-bomb", "Cluster Bomb", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.RANGER, "Explosive Arrow", SkillType.BOW)
                        .value(number("bomblets", 4))
                        .value(seconds("delay", 0.5))
                        .value(percent("damage", 0.40))
                        .value(multiplier("radius-multiplier", 0.5))
                        .rerollWeight(10).build(),
                SkillAugment.builder("wildfire", "Wildfire", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).skill(Role.RANGER, "Napalm Arrow", SkillType.BOW)
                        .value(blocks("growth-per-second", 1))
                        .value(blocks("max-growth", 4))
                        .rerollWeight(20).build(),
                // Ranger, second wave (CLANS-301)
                SkillAugment.builder("twin-gale", "Twin Gale", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.RANGER, "Wind Dagger", SkillType.SWORD)
                        .value(number("charges", 2))
                        .rerollWeight(3).build(),
                SkillAugment.builder("fleetfoot", "Fleetfoot", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.RANGER, "Agility", SkillType.AXE)
                        .value(number("speed-level", 4))
                        .rerollWeight(8).build(),
                SkillAugment.builder("tailwind", "Tailwind", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.RANGER, "Wind Burst", SkillType.AXE)
                        .value(number("charges", 2))
                        .rerollWeight(8).build(),
                SkillAugment.builder("quickdraw", "Quickdraw", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.RANGER, "Tri-Shot", SkillType.BOW)
                        .value(seconds("cooldown-per-hit", 1))
                        .rerollWeight(8).build(),
                SkillAugment.builder("volley", "Volley", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.RANGER, "Tri-Shot", SkillType.BOW)
                        .rerollWeight(3).build(),
                SkillAugment.builder("double-tether", "Double Tether", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.RANGER, "Roped Arrow", SkillType.BOW)
                        .value(number("charges", 2))
                        .rerollWeight(3).build(),
                SkillAugment.builder("crimson-tide", "Crimson Tide", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.WARLOCK, "Blood Sphere", SkillType.SWORD)
                        .rerollWeight(10).build(),
                SkillAugment.builder("blood-pact", "Blood Pact", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .formerTiers(2).skill(Role.WARLOCK, "Bloodshed", SkillType.AXE)
                        .value(percent("damage", 0.75))
                        .rerollWeight(20).build(),

                // Second wave: Assassin (CLANS-299)
                SkillAugment.builder("twin-edge", "Twin Edge", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Sever", SkillType.SWORD)
                        .value(number("charges", 2))
                        .rerollWeight(10).build(),
                SkillAugment.builder("frenzy", "Frenzy", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Slash", SkillType.SWORD)
                        .rerollWeight(10).build(),
                SkillAugment.builder("bounding", "Bounding", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Leap", SkillType.AXE)
                        .value(number("charges", 3))
                        .rerollWeight(10).build(),
                SkillAugment.builder("springheel", "Springheel", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Leap", SkillType.AXE)
                        .value(percent("velocity-increase", 0.50))
                        .rerollWeight(10).build(),
                SkillAugment.builder("second-chance", "Second Chance", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, "Recall", SkillType.PASSIVE_A)
                        .value(number("charges", 2))
                        .rerollWeight(10).build(),
                SkillAugment.builder("rewind", "Rewind", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.ASSASSIN, "Recall", SkillType.PASSIVE_A)
                        .rerollWeight(2).build(),
                SkillAugment.builder("vanishing-act", "Vanishing Act", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.ASSASSIN, "Smoke Bomb", SkillType.PASSIVE_A)
                        .rerollWeight(2).build(),

                // Knight and Brute second wave (CLANS-300)
                SkillAugment.builder("shockwave", "Shockwave", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, "Hilt Smash", SkillType.SWORD)
                        .value(blocks("radius", 3))
                        .value(percent("damage", 0.50))
                        .rerollWeight(12).build(),
                SkillAugment.builder("overcharge", "Overcharge", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, "Swordsmanship", SkillType.PASSIVE_A).orSkill("Deflection")
                        .value(number("charges", 1))
                        .rerollWeight(12).build(),
                SkillAugment.builder("headhunter", "Headhunter", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.BRUTE, "Skullsplitter", SkillType.AXE)
                        .value(number("enemies", 2))
                        .rerollWeight(3).build(),
                SkillAugment.builder("aftershock", "Aftershock", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.BRUTE, "Seismic Slam", SkillType.AXE)
                        .value(percent("cooldown-per-hit", 0.25))
                        .value(multiplier("fall-damage-multiplier", 2))
                        .rerollWeight(3).build(),
                SkillAugment.builder("rampage", "Rampage", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.BRUTE, "Takedown", SkillType.AXE)
                        .value(percent("velocity-increase", 0.35))
                        .value(percent("cooldown-on-hit", 0.50))
                        .rerollWeight(10).build(),
                SkillAugment.builder("bellow", "Bellow", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.BRUTE, "Threatening Shout", SkillType.AXE)
                        .value(multiplier("radius-multiplier", 1.5))
                        .rerollWeight(20).build(),

                // Warlock third wave (CLANS-304)
                SkillAugment.builder("hemorrhage", "Hemorrhage", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.WARLOCK, "Leech", SkillType.SWORD)
                        .value(blocks("range", 4))
                        .rerollWeight(8).build(),
                SkillAugment.builder("martyr", "Martyr", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.WARLOCK, "Blood Barrier", SkillType.AXE)
                        .rerollWeight(3).build(),
                SkillAugment.builder("twin-shade", "Twin Shade", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.WARLOCK, "Clone", SkillType.AXE)
                        .value(number("charges", 2))
                        .rerollWeight(3).build(),
                SkillAugment.builder("chain-of-souls", "Chain of Souls", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.WARLOCK, "Soul Bonds", SkillType.PASSIVE_A)
                        .value(number("allies", 1))
                        .rerollWeight(8).build(),
                // Knight third wave (CLANS-305)
                SkillAugment.builder("counterstrike", "Counterstrike", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.KNIGHT, "Riposte", SkillType.SWORD)
                        .rerollWeight(3).build(),
                SkillAugment.builder("phalanx", "Phalanx", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.KNIGHT, "Defensive Stance", SkillType.SWORD)
                        .value(percent("damage-reduction", 0.30))
                        .value(blocks("range", 4))
                        .rerollWeight(3).build(),
                SkillAugment.builder("bash", "Bash", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, "Shield Smash", SkillType.AXE)
                        .value(seconds("stun", 1))
                        .rerollWeight(8).build(),
                SkillAugment.builder("iron-will", "Iron Will", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.KNIGHT, "Fortitude", SkillType.PASSIVE_B)
                        .value(percent("health-threshold", 0.30))
                        .value(multiplier("heal-multiplier", 2))
                        .rerollWeight(8).build()
        );
    }
}
