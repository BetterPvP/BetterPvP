package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import me.mykindos.betterpvp.champions.item.augment.override.Echoes;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.SkillTag;

import java.util.List;
import java.util.function.Predicate;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.*;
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
public final class GenericAugments {

    // Each augment's id, shared by its entry below and the overrides bound for it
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

    /** A skill Echo can recast: one with a cooldown that is not a toggle, a channel or a movement skill. */
    private static final Predicate<IChampionsSkill> ECHOABLE = skill -> skill instanceof CooldownSkill
            && !(skill instanceof ToggledSkill)
            && !(skill instanceof ChannelledSkill)
            && !skill.hasSkillTag(SkillTag.MOVEMENT);

    private GenericAugments() {
    }

    /**
     * @return every generic augment, built afresh; {@link AugmentsModule} binds them into the catalogue
     */
    public static List<SkillAugment> all() {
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
                        .rewrites((skill, own) -> own instanceof ProjectileSkillInteraction<?, ?> projectile
                                && projectile.allowsExtraProjectiles())
                        .overrideStats(OverrideStats.multiplier(SkillStat.COOLDOWN, COOLDOWN_MULTIPLIER))
                        .rerollWeight(35).build(),
                SkillAugment.builder(PIERCE, "Pierce", AugmentKind.GENERIC_OVERRIDE, EPIC, 1)
                        .formerTiers(2).target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                        .value(PIERCES, 2)
                        .value(DAMAGE, 0.80)
                        .rewrites((skill, own) -> own instanceof ProjectileSkillInteraction<?, ?> projectile
                                && !projectile.piercesEveryTarget())
                        .rerollWeight(40).build(),
                SkillAugment.builder(CHAIN, "Chain", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                        .value(JUMPS, 3)
                        .value(RANGE, 6)
                        .value(STRENGTH, 0.70)
                        .rewrites((skill, own) -> own instanceof ProjectileSkillInteraction<?, ?>)
                        .rerollWeight(35).build(),
                SkillAugment.builder(ECHO, "Echo", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(2).target(AugmentTarget.ACTIVE)
                        .requires(ECHOABLE, "champions.augment.requirement.echoable")
                        .value(DELAY, 1)
                        .value(STRENGTH, 0.60)
                        .value(COOLDOWN_MULTIPLIER, 1.25)
                        // A prepared arrow's use readies the next shot rather than firing (Tri-Shot's its volley), so
                        // recasting it would only ready it again
                        .rewrites((skill, own) -> own instanceof SkillInteraction<?>
                                && !(skill instanceof PreparedArrowSkill))
                        .overrideStats(OverrideStats.multiplier(SkillStat.COOLDOWN, COOLDOWN_MULTIPLIER)
                                .and(Echoes.RECAST_STRENGTH))
                        .rerollWeight(20).build(),
                SkillAugment.builder(CONCENTRATED, "Concentrated", AugmentKind.GENERIC_OVERRIDE, LEGENDARY, 1)
                        .formerTiers(3).target(AugmentTarget.ACTIVE).requires(SkillTag.AREA)
                        .value(RADIUS_MULTIPLIER, 0.65)
                        .value(STRENGTH_INCREASE, 0.45)
                        .rewrites((skill, own) -> own instanceof SkillInteraction<?>)
                        .overrideStats(OverrideStats.multiplier(SkillStat.RADIUS, RADIUS_MULTIPLIER)
                                .and((use, stat) -> stat == SkillStat.DAMAGE || stat == SkillStat.HEALING
                                        ? SkillStatModification.multiplier(1 + use.value(STRENGTH_INCREASE))
                                        : SkillStatModification.NONE))
                        .rerollWeight(40).build()
        );
    }
}
