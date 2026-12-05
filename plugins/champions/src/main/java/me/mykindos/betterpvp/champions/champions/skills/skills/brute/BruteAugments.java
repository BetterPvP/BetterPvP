package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.champions.item.augment.AugmentKind;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.List;
import java.util.Set;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.multiplier;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.number;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.percent;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValue.seconds;
import static me.mykindos.betterpvp.core.item.ItemRarity.EPIC;
import static me.mykindos.betterpvp.core.item.ItemRarity.LEGENDARY;
import static me.mykindos.betterpvp.core.item.ItemRarity.MYTHICAL;

/**
 * The Brute's skill-specific augments, each rewriting one of its skills through the override of the same id in
 * {@link BruteOverrides}. The values here are defaults; the live ones come from {@code augments.yml}.
 */
@Module
public interface BruteAugments {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> bruteAugments() {
        return Set.copyOf(List.of(
                SkillAugment.builder("maelstrom", "Maelstrom", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.BRUTE, "Whirlwind Sword", SkillType.SWORD)
                        .value(seconds("channel", 3))
                        .value(seconds("pulse", 0.5))
                        .value(percent("damage", 0.40))
                        .weights(6, 10).build(),
                SkillAugment.builder("grappling-hook", "Grappling Hook", AugmentKind.SKILL_OVERRIDE, EPIC, 1)
                        .skill(Role.BRUTE, "Flesh Hook", SkillType.SWORD)
                        .weights(20, 20).build(),
                SkillAugment.builder("headhunter", "Headhunter", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.BRUTE, "Skullsplitter", SkillType.AXE)
                        .value(number("enemies", 2))
                        .weights(3, 3).build(),
                SkillAugment.builder("aftershock", "Aftershock", AugmentKind.SKILL_OVERRIDE, MYTHICAL, 1)
                        .skill(Role.BRUTE, "Seismic Slam", SkillType.AXE)
                        .value(percent("cooldown-per-hit", 0.25))
                        .value(multiplier("fall-damage-multiplier", 2))
                        .weights(3, 3).build(),
                SkillAugment.builder("rampage", "Rampage", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.BRUTE, "Takedown", SkillType.AXE)
                        .value(percent("velocity-increase", 0.35))
                        .value(percent("cooldown-on-hit", 0.50))
                        .weights(6, 10).build(),
                SkillAugment.builder("bellow", "Bellow", AugmentKind.SKILL_OVERRIDE, LEGENDARY, 1)
                        .skill(Role.BRUTE, "Threatening Shout", SkillType.AXE)
                        .value(multiplier("radius-multiplier", 1.5))
                        .weights(20, 20).build()
        ));
    }
}
