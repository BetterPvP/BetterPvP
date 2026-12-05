package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.charges.ChargesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.LeapInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.SpringheelInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Recall;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.RecallInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBomb;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBombInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.FrenzyInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.SlashInteraction;
import me.mykindos.betterpvp.champions.item.augment.override.ChargeOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Blink;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.ShadowstepInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.AmbushInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.ARC;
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
    static SkillOverride shadowstep(Blink blink, ShadowstepInteraction.Factory shadowstep) {
        return SkillOverride.ofSkill(SHADOWSTEP, blink, tier -> shadowstep.create(blink));
    }

    @Provides
    @IntoSet
    static SkillOverride ambush(Backstab backstab, AmbushInteraction.Factory ambush) {
        return SkillOverride.ofSkill(AMBUSH, backstab, tier -> ambush.create(backstab, tier.value(ARC)));
    }

    // MARK: Second wave (CLANS-299)

    @Provides
    @IntoSet
    static SkillOverride twinEdge(ChargesInteraction.Factory<Skill> charges) {
        return ChargeOverrides.extraCharges(TWIN_EDGE, charges);
    }

    @Provides
    @IntoSet
    static SkillOverride frenzy(SlashInteraction slash) {
        return SkillOverride.ofSkill(FRENZY, slash.getSkill(), tier -> new FrenzyInteraction(slash));
    }

    @Provides
    @IntoSet
    static SkillOverride bounding(ChargesInteraction.Factory<Skill> charges) {
        return ChargeOverrides.extraCharges(BOUNDING, charges);
    }

    @Provides
    @IntoSet
    static SkillOverride springheel(LeapInteraction leap) {
        return SkillOverride.ofSkill(SPRINGHEEL, leap.getSkill(), tier -> new SpringheelInteraction(leap,
                tier.value(VELOCITY_INCREASE)));
    }

    @Provides
    @IntoSet
    static SkillOverride secondChance(ChargesInteraction.Factory<Skill> charges) {
        return ChargeOverrides.extraCharges(SECOND_CHANCE, charges);
    }

    @Provides
    @IntoSet
    static SkillOverride rewind(RecallInteraction recall, AxeReadyInteraction.Factory<Recall> axeReady) {
        return SkillOverride.ofSkill(REWIND, recall.getSkill(), tier -> axeReady.create(recall));
    }

    @Provides
    @IntoSet
    static SkillOverride vanishingAct(SmokeBombInteraction smokeBomb, AxeReadyInteraction.Factory<SmokeBomb> axeReady) {
        return SkillOverride.ofSkill(VANISHING_ACT, smokeBomb.getSkill(), tier -> axeReady.create(smokeBomb));
    }
}
