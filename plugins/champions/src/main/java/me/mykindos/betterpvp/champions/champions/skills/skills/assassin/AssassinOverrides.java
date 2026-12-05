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
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.BloodthirstInteraction;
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

/**
 * The Assassin's skill-specific behaviour overrides. First wave (CLANS-220): Shadowstep rewrites Blink, Ambush rewrites
 * Backstab. Second wave (CLANS-299): Twin Edge (Sever), Bloodthirst (Slash), Bounding and Springheel (Leap),
 * Second Chance and Rewind (Recall), Vanishing Act (Smoke Bomb).
 */
@Module
public interface AssassinOverrides {

    @Provides
    @IntoSet
    static SkillOverride shadowstep(Blink blink, SkillLevelService levels, SkillCosts costs,
                                    TeleportRules teleportRules) {
        return SkillOverride.ofSkill("shadowstep", blink,
                        tier -> new ShadowstepInteraction(blink, levels, costs, teleportRules))
                .withStats(SkillOverride.StatChange.flat(SkillStat.COOLDOWN, "cooldown-increase"));
    }

    @Provides
    @IntoSet
    static SkillOverride ambush(Backstab backstab, SkillLevelService levels, SkillCosts costs) {
        return SkillOverride.ofSkill("ambush", backstab,
                tier -> new AmbushInteraction(backstab, levels, costs,
                        tier.getAugment().value("arc", tier.getTier())));
    }

    // MARK: Second wave (CLANS-299)

    @Provides
    @IntoSet
    static SkillOverride twinEdge(Sever sever, SkillCharges charges) {
        return ChargeOverrides.extraCharges("twin-edge", charges, sever);
    }

    @Provides
    @IntoSet
    static SkillOverride bloodthirst(SlashInteraction slash) {
        return SkillOverride.ofSkill("bloodthirst", slash.getSkill(), tier -> new BloodthirstInteraction(slash));
    }

    @Provides
    @IntoSet
    static SkillOverride bounding(Leap leap, SkillCharges charges) {
        return ChargeOverrides.extraCharges("bounding", charges, leap);
    }

    @Provides
    @IntoSet
    static SkillOverride springheel(LeapInteraction leap) {
        return SkillOverride.ofSkill("springheel", leap.getSkill(), tier -> new SpringheelInteraction(leap,
                tier.getAugment().value("velocity-increase", tier.getTier())));
    }

    @Provides
    @IntoSet
    static SkillOverride secondChance(Recall recall, SkillCharges charges) {
        return ChargeOverrides.extraCharges("second-chance", charges, recall);
    }

    @Provides
    @IntoSet
    static SkillOverride rewind(RecallInteraction recall, SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill("rewind", recall.getSkill(), tier -> new AxeReadyInteraction<>(recall, cooldowns));
    }

    @Provides
    @IntoSet
    static SkillOverride vanishingAct(SmokeBombInteraction smokeBomb, SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill("vanishing-act", smokeBomb.getSkill(),
                tier -> new AxeReadyInteraction<>(smokeBomb, cooldowns));
    }
}
