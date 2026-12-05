package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Leap;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.LeapInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.SpringheelInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Recall;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.RecallInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBombInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.FrenzyInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Sever;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.SlashInteraction;
import me.mykindos.betterpvp.champions.item.augment.override.ChargeOverrides;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Blink;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.ShadowstepInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.AmbushInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.core.framework.TeleportRules;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.ARC;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.COOLDOWN_INCREASE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.VELOCITY_INCREASE;
import static me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments.AMBUSH;
import static me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments.BOUNDING;
import static me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments.FRENZY;
import static me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments.REWIND;
import static me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments.SECOND_CHANCE;
import static me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments.SHADOWSTEP;
import static me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments.SPRINGHEEL;
import static me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments.TWIN_EDGE;
import static me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments.VANISHING_ACT;

/**
 * The Assassin's skill-specific behaviour overrides. First wave (CLANS-220): Shadowstep rewrites Blink, Ambush rewrites
 * Backstab. Second wave (CLANS-299): Twin Edge (Sever), Frenzy (Slash), Bounding and Springheel (Leap),
 * Second Chance and Rewind (Recall), Vanishing Act (Smoke Bomb).
 */
@Module
public interface AssassinOverrides {

    @Provides
    @IntoSet
    static SkillOverride shadowstep(Blink blink, SkillLevelService levels, SkillCosts costs,
                                    TeleportRules teleportRules) {
        return SkillOverride.ofSkill(SHADOWSTEP, blink,
                        tier -> new ShadowstepInteraction(blink, levels, costs, teleportRules))
                .withStats(SkillOverride.StatChange.flat(SkillStat.COOLDOWN, COOLDOWN_INCREASE));
    }

    @Provides
    @IntoSet
    static SkillOverride ambush(Backstab backstab, SkillLevelService levels, SkillCosts costs) {
        return SkillOverride.ofSkill(AMBUSH, backstab,
                tier -> new AmbushInteraction(backstab, levels, costs,
                        tier.value(ARC)));
    }

    // MARK: Second wave (CLANS-299)

    @Provides
    @IntoSet
    static SkillOverride twinEdge(Sever sever, SkillCharges charges) {
        return ChargeOverrides.extraCharges(TWIN_EDGE, charges, sever);
    }

    @Provides
    @IntoSet
    static SkillOverride frenzy(SlashInteraction slash) {
        return SkillOverride.ofSkill(FRENZY, slash.getSkill(), tier -> new FrenzyInteraction(slash));
    }

    @Provides
    @IntoSet
    static SkillOverride bounding(Leap leap, SkillCharges charges) {
        return ChargeOverrides.extraCharges(BOUNDING, charges, leap);
    }

    @Provides
    @IntoSet
    static SkillOverride springheel(LeapInteraction leap) {
        return SkillOverride.ofSkill(SPRINGHEEL, leap.getSkill(), tier -> new SpringheelInteraction(leap,
                tier.value(VELOCITY_INCREASE)));
    }

    @Provides
    @IntoSet
    static SkillOverride secondChance(Recall recall, SkillCharges charges) {
        return ChargeOverrides.extraCharges(SECOND_CHANCE, charges, recall);
    }

    @Provides
    @IntoSet
    static SkillOverride rewind(RecallInteraction recall, SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill(REWIND, recall.getSkill(), tier -> new AxeReadyInteraction<>(recall, cooldowns));
    }

    @Provides
    @IntoSet
    static SkillOverride vanishingAct(SmokeBombInteraction smokeBomb, SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill(VANISHING_ACT, smokeBomb.getSkill(),
                tier -> new AxeReadyInteraction<>(smokeBomb, cooldowns));
    }
}
