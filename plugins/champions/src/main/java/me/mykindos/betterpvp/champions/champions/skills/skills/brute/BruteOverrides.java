package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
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
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.CHANNEL;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.COOLDOWN_ON_HIT;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.COOLDOWN_SHARE_PER_HIT;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DAMAGE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.ENEMIES;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.FALL_DAMAGE_MULTIPLIER;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.PULSE;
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
    static SkillOverride maelstrom(WhirlwindSwordInteraction whirlwind, MaelstromInteraction.Factory maelstrom) {
        return SkillOverride.ofSkill(MAELSTROM, whirlwind.getSkill(),
                tier -> maelstrom.create(whirlwind, tier.value(CHANNEL), tier.value(PULSE), tier.value(DAMAGE)));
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
    static SkillOverride headhunter(SkullsplitterInteraction skullsplitter, HeadhunterInteraction.Factory headhunter) {
        return SkillOverride.ofSkill(HEADHUNTER, skullsplitter.getSkill(),
                tier -> headhunter.create(skullsplitter, (int) tier.value(ENEMIES)));
    }

    @Provides
    @IntoSet
    static SkillOverride aftershock(SeismicSlamInteraction seismicSlam, AftershockInteraction.Factory aftershock) {
        return SkillOverride.ofSkill(AFTERSHOCK, seismicSlam.getSkill(),
                tier -> aftershock.create(seismicSlam.getSkill(), tier.value(COOLDOWN_SHARE_PER_HIT),
                        tier.value(FALL_DAMAGE_MULTIPLIER)));
    }

    @Provides
    @IntoSet
    static SkillOverride rampage(TakedownInteraction takedown, RampageInteraction.Factory rampage) {
        return SkillOverride.ofSkill(RAMPAGE, takedown.getSkill(),
                tier -> rampage.create(takedown.getSkill(), tier.value(VELOCITY_INCREASE),
                        tier.value(COOLDOWN_ON_HIT)));
    }

    /** Bellow keeps Threatening Shout's behaviour and widens the radius it hits in. */
    @Provides
    @IntoSet
    static SkillOverride bellow(ThreateningShoutInteraction shout) {
        return SkillOverride.ofSkill(BELLOW, shout.getSkill(), tier -> shout);
    }
}
