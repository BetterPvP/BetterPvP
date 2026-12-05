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

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.CHANNEL;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.COOLDOWN_ON_HIT;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.COOLDOWN_SHARE_PER_HIT;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DAMAGE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.ENEMIES;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.FALL_DAMAGE_MULTIPLIER;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.PULSE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.RADIUS_MULTIPLIER;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.VELOCITY_INCREASE;
import static me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteAugments.AFTERSHOCK;
import static me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteAugments.BELLOW;
import static me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteAugments.GRAPPLING_HOOK;
import static me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteAugments.HEADHUNTER;
import static me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteAugments.MAELSTROM;
import static me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteAugments.RAMPAGE;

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
        return SkillOverride.ofSkill(MAELSTROM, whirlwind.getSkill(),
                tier -> new MaelstromInteraction(whirlwind, levels, costs, interrupts, effects,
                        tier.value(CHANNEL),
                        tier.value(PULSE),
                        tier.value(DAMAGE),
                        player -> clients.search().online(player).getGamer().isHoldingRightClick()));
    }

    @Provides
    @IntoSet
    static SkillOverride grapplingHook(FleshHookInteraction fleshHook) {
        return SkillOverride.ofSkill(GRAPPLING_HOOK, fleshHook.getSkill(),
                tier -> new GrapplingHookInteraction(fleshHook));
    }

    // Second wave (CLANS-300)

    @Provides
    @IntoSet
    static SkillOverride headhunter(SkullsplitterInteraction skullsplitter, SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill(HEADHUNTER, skullsplitter.getSkill(),
                tier -> new HeadhunterInteraction(skullsplitter, cooldowns,
                        (int) tier.value(ENEMIES)));
    }

    @Provides
    @IntoSet
    static SkillOverride aftershock(SeismicSlamInteraction seismicSlam, SkillLevelService levels, SkillCosts costs,
                                    EffectManager effects, ActorStateStore state, DamageEventProcessor damage,
                                    SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill(AFTERSHOCK, seismicSlam.getSkill(),
                tier -> new AftershockInteraction(seismicSlam.getSkill(), levels, costs, effects, state, damage,
                        cooldowns,
                        tier.value(COOLDOWN_SHARE_PER_HIT),
                        tier.value(FALL_DAMAGE_MULTIPLIER)));
    }

    @Provides
    @IntoSet
    static SkillOverride rampage(TakedownInteraction takedown, SkillLevelService levels, SkillCosts costs,
                                 TaskScheduler scheduler, EffectManager effects, ActorStateStore state,
                                 DamageEventProcessor damage, SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill(RAMPAGE, takedown.getSkill(),
                tier -> new RampageInteraction(takedown.getSkill(), levels, costs, scheduler, effects, state, damage,
                        cooldowns,
                        tier.value(VELOCITY_INCREASE),
                        tier.value(COOLDOWN_ON_HIT)));
    }

    /** Bellow keeps Threatening Shout's behaviour and widens the radius it hits in. */
    @Provides
    @IntoSet
    static SkillOverride bellow(ThreateningShoutInteraction shout) {
        return SkillOverride.ofSkill(BELLOW, shout.getSkill(), tier -> shout)
                .withStats(SkillOverride.StatChange.multiplier(SkillStat.RADIUS, RADIUS_MULTIPLIER));
    }
}
