package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodBarrier;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Bloodshed;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Clone;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SoulBonds;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.BloodSphere;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Leech;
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
 * The Warlock's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link WarlockOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
public final class WarlockAugments {

    // Each augment's id, shared by its entry below and the overrides bound for it
    public static final AugmentId CRIMSON_TIDE = AugmentId.of("crimson-tide");
    public static final AugmentId BLOOD_PACT = AugmentId.of("blood-pact");
    public static final AugmentId HEMORRHAGE = AugmentId.of("hemorrhage");
    public static final AugmentId MARTYR = AugmentId.of("martyr");
    public static final AugmentId TWIN_SHADE = AugmentId.of("twin-shade");
    public static final AugmentId CHAIN_OF_SOULS = AugmentId.of("chain-of-souls");

    private WarlockAugments() {
    }

    /**
     * @return every skill-specific Warlock augment, built afresh; {@link WarlockModule} binds them into the catalogue
     */
    public static List<SkillAugment> all() {
        return List.of(
                SkillAugment.builder(CRIMSON_TIDE, "Crimson Tide", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.WARLOCK, BloodSphere.class, SkillType.SWORD)
                        .rerollWeight(10).build(),
                SkillAugment.builder(BLOOD_PACT, "Blood Pact", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .formerTiers(2).skill(Role.WARLOCK, Bloodshed.class, SkillType.AXE)
                        .value(DAMAGE, 0.75)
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
                        // Clone holds one use of its own: the crystal's charges are that and one more
                        .overrideStats(ChargeOverrides.EXTRA_CHARGES)
                        .rerollWeight(3).build(),
                SkillAugment.builder(CHAIN_OF_SOULS, "Chain of Souls", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.WARLOCK, SoulBonds.class, SkillType.PASSIVE_A)
                        .value(ALLIES, 1)
                        .rerollWeight(8).build()
        );
    }
}
