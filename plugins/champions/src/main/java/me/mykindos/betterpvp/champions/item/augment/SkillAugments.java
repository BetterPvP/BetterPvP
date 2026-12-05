package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Blink;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Leap;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Recall;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBomb;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Sever;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Slash;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.SeismicSlam;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.Skullsplitter;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.Takedown;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.ThreateningShout;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.FleshHook;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.WhirlwindSword;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BullsCharge;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.MagneticAxe;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.ShieldSmash;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Deflection;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Fortitude;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Swordsmanship;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.DefensiveStance;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.HiltSmash;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.Riposte;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FireBlast;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.IcePrison;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.LightningOrb;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.ArcticArmour;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.Blizzard;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.Agility;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WindBurst;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ExplosiveArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.NapalmArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.RopedArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TriShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WindDagger;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodBarrier;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Bloodshed;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Clone;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SoulBonds;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.BloodSphere;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Leech;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.List;
import java.util.function.Predicate;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.*;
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

    // Each augment's id, shared by its entry below and the SkillOverrides bound for it
    public static final AugmentId SWORD_MASTERY = AugmentId.of("sword-mastery");
    public static final AugmentId AXE_MASTERY = AugmentId.of("axe-mastery");
    public static final AugmentId BOW_MASTERY = AugmentId.of("bow-mastery");
    public static final AugmentId PASSIVE_MASTERY = AugmentId.of("passive-mastery");
    public static final AugmentId SWIFTNESS = AugmentId.of("swiftness");
    public static final AugmentId EFFICIENCY = AugmentId.of("efficiency");
    public static final AugmentId POTENCY = AugmentId.of("potency");
    public static final AugmentId PERSISTENCE = AugmentId.of("persistence");
    public static final AugmentId EXPANSE = AugmentId.of("expanse");
    public static final AugmentId MULTISHOT = AugmentId.of("multishot");
    public static final AugmentId PIERCE = AugmentId.of("pierce");
    public static final AugmentId CHAIN = AugmentId.of("chain");
    public static final AugmentId ECHO = AugmentId.of("echo");
    public static final AugmentId CONCENTRATED = AugmentId.of("concentrated");
    public static final AugmentId SHADOWSTEP = AugmentId.of("shadowstep");
    public static final AugmentId AMBUSH = AugmentId.of("ambush");
    public static final AugmentId MAELSTROM = AugmentId.of("maelstrom");
    public static final AugmentId GRAPPLING_HOOK = AugmentId.of("grappling-hook");
    public static final AugmentId JUGGERNAUT = AugmentId.of("juggernaut");
    public static final AugmentId BOOMERANG = AugmentId.of("boomerang");
    public static final AugmentId METEOR = AugmentId.of("meteor");
    public static final AugmentId GLACIAL_WALL = AugmentId.of("glacial-wall");
    public static final AugmentId BALL_LIGHTNING = AugmentId.of("ball-lightning");
    public static final AugmentId PERMAFROST = AugmentId.of("permafrost");
    public static final AugmentId WHITEOUT = AugmentId.of("whiteout");
    public static final AugmentId CLUSTER_BOMB = AugmentId.of("cluster-bomb");
    public static final AugmentId WILDFIRE = AugmentId.of("wildfire");
    public static final AugmentId TWIN_GALE = AugmentId.of("twin-gale");
    public static final AugmentId FLEETFOOT = AugmentId.of("fleetfoot");
    public static final AugmentId TAILWIND = AugmentId.of("tailwind");
    public static final AugmentId QUICKDRAW = AugmentId.of("quickdraw");
    public static final AugmentId VOLLEY = AugmentId.of("volley");
    public static final AugmentId DOUBLE_TETHER = AugmentId.of("double-tether");
    public static final AugmentId CRIMSON_TIDE = AugmentId.of("crimson-tide");
    public static final AugmentId BLOOD_PACT = AugmentId.of("blood-pact");
    public static final AugmentId TWIN_EDGE = AugmentId.of("twin-edge");
    public static final AugmentId FRENZY = AugmentId.of("frenzy");
    public static final AugmentId BOUNDING = AugmentId.of("bounding");
    public static final AugmentId SPRINGHEEL = AugmentId.of("springheel");
    public static final AugmentId SECOND_CHANCE = AugmentId.of("second-chance");
    public static final AugmentId REWIND = AugmentId.of("rewind");
    public static final AugmentId VANISHING_ACT = AugmentId.of("vanishing-act");
    public static final AugmentId SHOCKWAVE = AugmentId.of("shockwave");
    public static final AugmentId OVERCHARGE = AugmentId.of("overcharge");
    public static final AugmentId HEADHUNTER = AugmentId.of("headhunter");
    public static final AugmentId AFTERSHOCK = AugmentId.of("aftershock");
    public static final AugmentId RAMPAGE = AugmentId.of("rampage");
    public static final AugmentId BELLOW = AugmentId.of("bellow");
    public static final AugmentId HEMORRHAGE = AugmentId.of("hemorrhage");
    public static final AugmentId MARTYR = AugmentId.of("martyr");
    public static final AugmentId TWIN_SHADE = AugmentId.of("twin-shade");
    public static final AugmentId CHAIN_OF_SOULS = AugmentId.of("chain-of-souls");
    public static final AugmentId COUNTERSTRIKE = AugmentId.of("counterstrike");
    public static final AugmentId PHALANX = AugmentId.of("phalanx");
    public static final AugmentId BASH = AugmentId.of("bash");
    public static final AugmentId IRON_WILL = AugmentId.of("iron-will");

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
                SkillAugment.builder(SWORD_MASTERY, "Sword Mastery", AugmentKind.LEVEL, UNCOMMON, 2)
                        .target(AugmentTarget.SWORD).value(LEVELS, 1, 2).rerollWeight(60).build(),
                SkillAugment.builder(AXE_MASTERY, "Axe Mastery", AugmentKind.LEVEL, UNCOMMON, 2)
                        .target(AugmentTarget.AXE).value(LEVELS, 1, 2).rerollWeight(60).build(),
                SkillAugment.builder(BOW_MASTERY, "Bow Mastery", AugmentKind.LEVEL, UNCOMMON, 2)
                        .target(AugmentTarget.BOW).value(LEVELS, 1, 2).rerollWeight(60).build(),
                SkillAugment.builder(PASSIVE_MASTERY, "Passive Mastery", AugmentKind.LEVEL, EPIC, 1)
                        .target(AugmentTarget.PASSIVE).value(LEVELS, 1).rerollWeight(30).build(),

                // Stat augments
                SkillAugment.builder(SWIFTNESS, "Swiftness", AugmentKind.STAT, COMMON, 4)
                        .target(AugmentTarget.ANY).value(COOLDOWN_REDUCTION, 0.08, 0.12, 0.16, 0.20)
                        .rerollWeight(80).build(),
                SkillAugment.builder(EFFICIENCY, "Efficiency", AugmentKind.STAT, COMMON, 4)
                        .target(AugmentTarget.ANY).value(ENERGY_REDUCTION, 0.10, 0.15, 0.20, 0.25)
                        .rerollWeight(80).build(),
                SkillAugment.builder(POTENCY, "Potency", AugmentKind.STAT, UNCOMMON, 3)
                        .target(AugmentTarget.ANY).value(DAMAGE_INCREASE, 0.06, 0.10, 0.15)
                        .rerollWeight(75).build(),
                SkillAugment.builder(PERSISTENCE, "Persistence", AugmentKind.STAT, COMMON, 3)
                        .target(AugmentTarget.ANY).value(DURATION_INCREASE, 0.10, 0.20, 0.30)
                        .rerollWeight(75).build(),
                SkillAugment.builder(EXPANSE, "Expanse", AugmentKind.STAT, COMMON, 3)
                        .target(AugmentTarget.ANY).requires(SkillTag.AREA)
                        .value(RADIUS_INCREASE, 0.10, 0.15, 0.20).rerollWeight(65).build(),

                // Generic behaviour overrides
                SkillAugment.builder(MULTISHOT, "Multishot", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                        .value(PROJECTILES, 3)
                        .value(SPREAD, 15)
                        .value(DAMAGE, 0.70)
                        .value(COOLDOWN_MULTIPLIER, 1.2)
                        .rerollWeight(35).build(),
                SkillAugment.builder(PIERCE, "Pierce", AugmentKind.GENERIC_OVERRIDE, EPIC, 1)
                        .formerTiers(2).target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                        .value(PIERCES, 2)
                        .value(DAMAGE, 0.80)
                        .rerollWeight(40).build(),
                SkillAugment.builder(CHAIN, "Chain", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                        .value(JUMPS, 3)
                        .value(RANGE, 6)
                        .value(STRENGTH, 0.70)
                        .rerollWeight(35).build(),
                SkillAugment.builder(ECHO, "Echo", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(2).target(AugmentTarget.ACTIVE)
                        .requires(ECHOABLE, "champions.augment.requirement.echoable")
                        .value(DELAY, 1)
                        .value(STRENGTH, 0.60)
                        .value(COOLDOWN_MULTIPLIER, 1.25)
                        .rerollWeight(20).build(),
                SkillAugment.builder(CONCENTRATED, "Concentrated", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).target(AugmentTarget.ACTIVE).requires(SkillTag.AREA)
                        .value(RADIUS_MULTIPLIER, 0.65)
                        .value(STRENGTH_INCREASE, 0.45)
                        .rerollWeight(40).build(),

                // Skill-specific overrides
                SkillAugment.builder(SHADOWSTEP, "Shadowstep", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Blink.class, SkillType.AXE)
                        .value(COOLDOWN_INCREASE, 2)
                        .rerollWeight(10).build(),
                SkillAugment.builder(AMBUSH, "Ambush", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(2).skill(Role.ASSASSIN, Backstab.class, SkillType.PASSIVE_B)
                        .value(ARC, 180)
                        .rerollWeight(20).build(),
                SkillAugment.builder(MAELSTROM, "Maelstrom", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.BRUTE, WhirlwindSword.class, SkillType.SWORD)
                        .value(CHANNEL, 3)
                        .value(PULSE, 0.5)
                        .value(DAMAGE, 0.40)
                        .rerollWeight(10).build(),
                SkillAugment.builder(GRAPPLING_HOOK, "Grappling Hook", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.BRUTE, FleshHook.class, SkillType.SWORD)
                        .rerollWeight(20).build(),
                SkillAugment.builder(JUGGERNAUT, "Juggernaut", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, BullsCharge.class, SkillType.AXE)
                        .value(CARRY, 2)
                        .value(STUN, 1)
                        .rerollWeight(10).build(),
                SkillAugment.builder(BOOMERANG, "Boomerang", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).skill(Role.KNIGHT, MagneticAxe.class, SkillType.AXE)
                        .value(DAMAGE, 0.90)
                        .rerollWeight(20).build(),
                SkillAugment.builder(METEOR, "Meteor", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.MAGE, FireBlast.class, SkillType.AXE)
                        .value(RANGE, 30)
                        .value(DELAY, 1)
                        .value(RADIUS_MULTIPLIER, 1.5)
                        .value(DAMAGE_INCREASE, 0.25)
                        .rerollWeight(10).build(),
                SkillAugment.builder(GLACIAL_WALL, "Glacial Wall", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(2).skill(Role.MAGE, IcePrison.class, SkillType.AXE)
                        .value(WIDTH, 7)
                        .value(HEIGHT, 3)
                        .rerollWeight(20).build(),
                // Mage third wave (CLANS-303)
                SkillAugment.builder(BALL_LIGHTNING, "Ball Lightning", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.MAGE, LightningOrb.class, SkillType.AXE)
                        .value(HOVER, 2)
                        .value(PULSE, 0.5)
                        .value(RADIUS, 3)
                        .value(DAMAGE, 0.25)
                        .rerollWeight(3).build(),
                SkillAugment.builder(PERMAFROST, "Permafrost", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.MAGE, ArcticArmour.class, SkillType.PASSIVE_A)
                        .value(LEVELS, 1)
                        .rerollWeight(8).build(),
                SkillAugment.builder(WHITEOUT, "Whiteout", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.MAGE, Blizzard.class, SkillType.SWORD)
                        .value(EXPOSURE, 2)
                        .value(STUN, 1)
                        .rerollWeight(8).build(),
                SkillAugment.builder(CLUSTER_BOMB, "Cluster Bomb", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.RANGER, ExplosiveArrow.class, SkillType.BOW)
                        .value(BOMBLETS, 4)
                        .value(DELAY, 0.5)
                        .value(DAMAGE, 0.40)
                        .value(RADIUS_MULTIPLIER, 0.5)
                        .rerollWeight(10).build(),
                SkillAugment.builder(WILDFIRE, "Wildfire", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).skill(Role.RANGER, NapalmArrow.class, SkillType.BOW)
                        .value(GROWTH_PER_SECOND, 1)
                        .value(MAX_GROWTH, 4)
                        .rerollWeight(20).build(),
                // Ranger, second wave (CLANS-301)
                SkillAugment.builder(TWIN_GALE, "Twin Gale", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.RANGER, WindDagger.class, SkillType.SWORD)
                        .value(CHARGES, 2)
                        .rerollWeight(3).build(),
                SkillAugment.builder(FLEETFOOT, "Fleetfoot", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.RANGER, Agility.class, SkillType.AXE)
                        .value(SPEED_LEVEL, 4)
                        .rerollWeight(8).build(),
                SkillAugment.builder(TAILWIND, "Tailwind", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.RANGER, WindBurst.class, SkillType.AXE)
                        .value(CHARGES, 2)
                        .rerollWeight(8).build(),
                SkillAugment.builder(QUICKDRAW, "Quickdraw", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.RANGER, TriShot.class, SkillType.BOW)
                        .value(COOLDOWN_SECONDS_PER_HIT, 1)
                        .rerollWeight(8).build(),
                SkillAugment.builder(VOLLEY, "Volley", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.RANGER, TriShot.class, SkillType.BOW)
                        .rerollWeight(3).build(),
                SkillAugment.builder(DOUBLE_TETHER, "Double Tether", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.RANGER, RopedArrow.class, SkillType.BOW)
                        .value(CHARGES, 2)
                        .rerollWeight(3).build(),
                SkillAugment.builder(CRIMSON_TIDE, "Crimson Tide", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.WARLOCK, BloodSphere.class, SkillType.SWORD)
                        .rerollWeight(10).build(),
                SkillAugment.builder(BLOOD_PACT, "Blood Pact", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .formerTiers(2).skill(Role.WARLOCK, Bloodshed.class, SkillType.AXE)
                        .value(DAMAGE, 0.75)
                        .rerollWeight(20).build(),

                // Second wave: Assassin (CLANS-299)
                SkillAugment.builder(TWIN_EDGE, "Twin Edge", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Sever.class, SkillType.SWORD)
                        .value(CHARGES, 2)
                        .rerollWeight(10).build(),
                SkillAugment.builder(FRENZY, "Frenzy", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Slash.class, SkillType.SWORD)
                        .rerollWeight(10).build(),
                SkillAugment.builder(BOUNDING, "Bounding", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Leap.class, SkillType.AXE)
                        .value(CHARGES, 3)
                        .rerollWeight(10).build(),
                SkillAugment.builder(SPRINGHEEL, "Springheel", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Leap.class, SkillType.AXE)
                        .value(VELOCITY_INCREASE, 0.50)
                        .rerollWeight(10).build(),
                SkillAugment.builder(SECOND_CHANCE, "Second Chance", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.ASSASSIN, Recall.class, SkillType.PASSIVE_A)
                        .value(CHARGES, 2)
                        .rerollWeight(10).build(),
                SkillAugment.builder(REWIND, "Rewind", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.ASSASSIN, Recall.class, SkillType.PASSIVE_A)
                        .rerollWeight(2).build(),
                SkillAugment.builder(VANISHING_ACT, "Vanishing Act", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.ASSASSIN, SmokeBomb.class, SkillType.PASSIVE_A)
                        .rerollWeight(2).build(),

                // Knight and Brute second wave (CLANS-300)
                SkillAugment.builder(SHOCKWAVE, "Shockwave", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, HiltSmash.class, SkillType.SWORD)
                        .value(RADIUS, 3)
                        .value(DAMAGE, 0.50)
                        .rerollWeight(12).build(),
                SkillAugment.builder(OVERCHARGE, "Overcharge", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.KNIGHT, Swordsmanship.class, SkillType.PASSIVE_A).orSkill(Deflection.class)
                        .value(CHARGES, 1)
                        .rerollWeight(12).build(),
                SkillAugment.builder(HEADHUNTER, "Headhunter", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.BRUTE, Skullsplitter.class, SkillType.AXE)
                        .value(ENEMIES, 2)
                        .rerollWeight(3).build(),
                SkillAugment.builder(AFTERSHOCK, "Aftershock", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.BRUTE, SeismicSlam.class, SkillType.AXE)
                        .value(COOLDOWN_SHARE_PER_HIT, 0.25)
                        .value(FALL_DAMAGE_MULTIPLIER, 2)
                        .rerollWeight(3).build(),
                SkillAugment.builder(RAMPAGE, "Rampage", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.BRUTE, Takedown.class, SkillType.AXE)
                        .value(VELOCITY_INCREASE, 0.35)
                        .value(COOLDOWN_ON_HIT, 0.50)
                        .rerollWeight(10).build(),
                SkillAugment.builder(BELLOW, "Bellow", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.BRUTE, ThreateningShout.class, SkillType.AXE)
                        .value(RADIUS_MULTIPLIER, 1.5)
                        .rerollWeight(20).build(),

                // Warlock third wave (CLANS-304)
                SkillAugment.builder(HEMORRHAGE, "Hemorrhage", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.WARLOCK, Leech.class, SkillType.SWORD)
                        .value(RANGE, 4)
                        .rerollWeight(8).build(),
                SkillAugment.builder(MARTYR, "Martyr", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.WARLOCK, BloodBarrier.class, SkillType.AXE)
                        .rerollWeight(3).build(),
                SkillAugment.builder(TWIN_SHADE, "Twin Shade", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.WARLOCK, Clone.class, SkillType.AXE)
                        .value(CHARGES, 2)
                        .rerollWeight(3).build(),
                SkillAugment.builder(CHAIN_OF_SOULS, "Chain of Souls", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.WARLOCK, SoulBonds.class, SkillType.PASSIVE_A)
                        .value(ALLIES, 1)
                        .rerollWeight(8).build(),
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
