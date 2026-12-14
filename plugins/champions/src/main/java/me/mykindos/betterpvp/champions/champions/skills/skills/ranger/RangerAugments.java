package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.Agility;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WindBurst;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ExplosiveArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.NapalmArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.RopedArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TriShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WindDagger;
import me.mykindos.betterpvp.champions.item.augment.AugmentId;
import me.mykindos.betterpvp.champions.item.augment.AugmentKind;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.override.ChargeOverrides;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.List;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.*;
import static me.mykindos.betterpvp.core.item.ItemRarity.EPIC;
import static me.mykindos.betterpvp.core.item.ItemRarity.LEGENDARY;
import static me.mykindos.betterpvp.core.item.ItemRarity.MYTHICAL;

/**
 * The Ranger's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link RangerOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
public final class RangerAugments {

    // Each augment's id, shared by its entry below and the overrides bound for it
    public static final AugmentId CLUSTER_BOMB = AugmentId.of("cluster-bomb");
    public static final AugmentId WILDFIRE = AugmentId.of("wildfire");
    public static final AugmentId TWIN_GALE = AugmentId.of("twin-gale");
    public static final AugmentId FLEETFOOT = AugmentId.of("fleetfoot");
    public static final AugmentId TAILWIND = AugmentId.of("tailwind");
    public static final AugmentId QUICKDRAW = AugmentId.of("quickdraw");
    public static final AugmentId VOLLEY = AugmentId.of("volley");
    public static final AugmentId DOUBLE_TETHER = AugmentId.of("double-tether");

    private RangerAugments() {
    }

    /**
     * @return every skill-specific Ranger augment, built afresh; {@link RangerModule} binds them into the catalogue
     */
    public static List<SkillAugment> all() {
        return List.of(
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
                        .rewrites(ChargeOverrides::takesExtraCharges).overrideStats(ChargeOverrides.EXTRA_CHARGES)
                        .rerollWeight(3).build(),
                SkillAugment.builder(FLEETFOOT, "Fleetfoot", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.RANGER, Agility.class, SkillType.AXE)
                        .value(SPEED_LEVEL, 4)
                        .rerollWeight(8).build(),
                SkillAugment.builder(TAILWIND, "Tailwind", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.RANGER, WindBurst.class, SkillType.AXE)
                        .value(CHARGES, 2)
                        .rewrites(ChargeOverrides::takesExtraCharges).overrideStats(ChargeOverrides.EXTRA_CHARGES)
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
                        // A prepared arrow, which extra charges leave alone: the rewrite pays its charges itself
                        .overrideStats(ChargeOverrides.EXTRA_CHARGES)
                        .rerollWeight(3).build()
        );
    }
}
