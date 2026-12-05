package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FireBlast;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.IcePrison;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.LightningOrb;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.ArcticArmour;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.Blizzard;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.item.augment.AugmentId;
import me.mykindos.betterpvp.champions.item.augment.AugmentKind;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.OverrideStats;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.List;
import java.util.Set;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.*;
import static me.mykindos.betterpvp.core.item.ItemRarity.EPIC;
import static me.mykindos.betterpvp.core.item.ItemRarity.LEGENDARY;
import static me.mykindos.betterpvp.core.item.ItemRarity.MYTHICAL;

/**
 * The Mage's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link MageOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
@Module
public interface MageAugments {

    // Each augment's id, shared by its entry below and the overrides bound for it
    AugmentId METEOR = AugmentId.of("meteor");
    AugmentId GLACIAL_WALL = AugmentId.of("glacial-wall");
    AugmentId BALL_LIGHTNING = AugmentId.of("ball-lightning");
    AugmentId PERMAFROST = AugmentId.of("permafrost");
    AugmentId WHITEOUT = AugmentId.of("whiteout");

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> mageAugments() {
        return Set.copyOf(List.of(
                SkillAugment.builder(METEOR, "Meteor", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.MAGE, FireBlast.class, SkillType.AXE)
                        .value(RANGE, 30)
                        .value(DELAY, 1)
                        .value(RADIUS_MULTIPLIER, 1.5)
                        .value(DAMAGE_INCREASE, 0.25)
                        .overrideStats(OverrideStats.multiplier(SkillStat.RADIUS, RADIUS_MULTIPLIER)
                                .and((use, stat) -> stat == SkillStat.DAMAGE
                                        ? SkillStatModification.multiplier(1 + use.value(DAMAGE_INCREASE))
                                        : SkillStatModification.NONE))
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
                        .rerollWeight(8).build()
        ));
    }
}
