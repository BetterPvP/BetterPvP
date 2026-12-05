package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.AftershockInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.HeadhunterInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.RampageInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.SeismicSlamInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.SkullsplitterInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.TakedownInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.ThreateningShoutInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.FleshHookInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.GrapplingHookInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.MaelstromInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.WhirlwindSwordInteraction;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;

/**
 * The Brute's skill-specific behaviour overrides (CLANS-228): Maelstrom rewrites Whirlwind Sword, Grappling Hook
 * rewrites Flesh Hook. Second wave (CLANS-300): Headhunter, Aftershock, Rampage and Bellow change the axe skills.
 * Binding one here is what makes its crystal obtainable (see {@code SkillAugmentRegistry}).
 */
@Module
public interface BruteOverrides {

    @Provides
    @IntoSet
    static SkillOverride maelstrom(WhirlwindSwordInteraction whirlwind, SkillLevelService levels, SkillCosts costs,
                                   ChannelInterrupts interrupts, EffectManager effects, ClientManager clients) {
        return SkillOverride.ofSkill("maelstrom", whirlwind.getSkill(),
                tier -> new MaelstromInteraction(whirlwind, levels, costs, interrupts, effects,
                        tier.getAugment().value("channel", tier.getTier()),
                        tier.getAugment().value("pulse", tier.getTier()),
                        tier.getAugment().value("damage", tier.getTier()),
                        player -> clients.search().online(player).getGamer().isHoldingRightClick()));
    }

    @Provides
    @IntoSet
    static SkillOverride grapplingHook(FleshHookInteraction fleshHook) {
        return SkillOverride.ofSkill("grappling-hook", fleshHook.getSkill(),
                tier -> new GrapplingHookInteraction(fleshHook));
    }

    // Second wave (CLANS-300)

    @Provides
    @IntoSet
    static SkillOverride headhunter(SkullsplitterInteraction skullsplitter, SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill("headhunter", skullsplitter.getSkill(),
                tier -> new HeadhunterInteraction(skullsplitter, cooldowns,
                        (int) tier.getAugment().value("enemies", tier.getTier())));
    }

    @Provides
    @IntoSet
    static SkillOverride aftershock(SeismicSlamInteraction seismicSlam, SkillLevelService levels, SkillCosts costs,
                                    EffectManager effects, ActorStateStore state, DamageEventProcessor damage,
                                    SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill("aftershock", seismicSlam.getSkill(),
                tier -> new AftershockInteraction(seismicSlam.getSkill(), levels, costs, effects, state, damage,
                        cooldowns,
                        tier.getAugment().value("cooldown-per-hit", tier.getTier()),
                        tier.getAugment().value("fall-damage-multiplier", tier.getTier())));
    }

    @Provides
    @IntoSet
    static SkillOverride rampage(TakedownInteraction takedown, SkillLevelService levels, SkillCosts costs,
                                 TaskScheduler scheduler, EffectManager effects, ActorStateStore state,
                                 DamageEventProcessor damage, SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill("rampage", takedown.getSkill(),
                tier -> new RampageInteraction(takedown.getSkill(), levels, costs, scheduler, effects, state, damage,
                        cooldowns,
                        tier.getAugment().value("velocity-increase", tier.getTier()),
                        tier.getAugment().value("cooldown-on-hit", tier.getTier())));
    }

    /** Bellow keeps Threatening Shout's behaviour and widens the radius it hits in. */
    @Provides
    @IntoSet
    static SkillOverride bellow(ThreateningShoutInteraction shout) {
        return SkillOverride.ofSkill("bellow", shout.getSkill(), tier -> shout)
                .withStats(SkillOverride.StatChange.multiplier(SkillStat.RADIUS, "radius-multiplier"));
    }
}
