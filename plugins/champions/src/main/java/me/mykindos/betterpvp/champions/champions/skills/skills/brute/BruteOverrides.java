package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.FleshHookInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.GrapplingHookInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.MaelstromInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.WhirlwindSwordInteraction;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.core.effects.EffectManager;

/**
 * The Brute's skill-specific behaviour overrides (CLANS-228): Maelstrom rewrites Whirlwind Sword, Grappling Hook
 * rewrites Flesh Hook. Binding one here is what makes its crystal obtainable (see {@code SkillAugmentRegistry}).
 */
@Module
public interface BruteOverrides {

    @Provides
    @IntoSet
    static SkillOverride maelstrom(WhirlwindSwordInteraction whirlwind, SkillLevelService levels, SkillCosts costs,
                                   ChannelInterrupts interrupts, EffectManager effects) {
        return SkillOverride.ofSkill("maelstrom", whirlwind.getSkill(),
                tier -> new MaelstromInteraction(whirlwind, levels, costs, interrupts, effects,
                        tier.getAugment().value("channel", tier.getTier()),
                        tier.getAugment().value("pulse", tier.getTier()),
                        tier.getAugment().value("damage", tier.getTier())));
    }

    @Provides
    @IntoSet
    static SkillOverride grapplingHook(FleshHookInteraction fleshHook) {
        return SkillOverride.ofSkill("grappling-hook", fleshHook.getSkill(),
                tier -> new GrapplingHookInteraction(fleshHook));
    }
}
