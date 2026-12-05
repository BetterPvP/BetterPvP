package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.SeismicSlam;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.Skullsplitter;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.Takedown;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.ThreateningShout;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.FleshHook;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.WhirlwindSword;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.item.augment.AugmentId;
import me.mykindos.betterpvp.champions.item.augment.AugmentKind;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.OverrideStats;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.List;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.*;
import static me.mykindos.betterpvp.core.item.ItemRarity.EPIC;
import static me.mykindos.betterpvp.core.item.ItemRarity.LEGENDARY;
import static me.mykindos.betterpvp.core.item.ItemRarity.MYTHICAL;

/**
 * The Brute's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link BruteOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
public final class BruteAugments {

    // Each augment's id, shared by its entry below and the overrides bound for it
    public static final AugmentId MAELSTROM = AugmentId.of("maelstrom");
    public static final AugmentId GRAPPLING_HOOK = AugmentId.of("grappling-hook");
    public static final AugmentId HEADHUNTER = AugmentId.of("headhunter");
    public static final AugmentId AFTERSHOCK = AugmentId.of("aftershock");
    public static final AugmentId RAMPAGE = AugmentId.of("rampage");
    public static final AugmentId BELLOW = AugmentId.of("bellow");

    private BruteAugments() {
    }

    /**
     * @return every skill-specific Brute augment, built afresh; {@link BruteModule} binds them into the catalogue
     */
    public static List<SkillAugment> all() {
        return List.of(
                SkillAugment.builder(MAELSTROM, "Maelstrom", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.BRUTE, WhirlwindSword.class, SkillType.SWORD)
                        .value(CHANNEL, 3)
                        .value(PULSE, 0.5)
                        .value(DAMAGE, 0.40)
                        .rerollWeight(10).build(),
                SkillAugment.builder(GRAPPLING_HOOK, "Grappling Hook", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.BRUTE, FleshHook.class, SkillType.SWORD)
                        .rerollWeight(20).build(),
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
                        .overrideStats(OverrideStats.multiplier(SkillStat.RADIUS, RADIUS_MULTIPLIER))
                        .rerollWeight(20).build()
        );
    }
}
