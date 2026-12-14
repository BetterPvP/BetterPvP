package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.DefensiveAuraInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FireBlastInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FissureInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.IcePrisonInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.LightningOrbInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.RuptureInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.ArcticArmourInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.GlacialBladeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.HolyLightInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.ImmolateInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.MagmaBladeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.MoltenShieldInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.NullBladeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.RootingAxeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.VoidInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.BlizzardInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.BlockTossInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.InfernoInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.PestilenceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.StaticLazerInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.SwarmInteraction;

/**
 * The mage skills, all of which run on interactions (CLANS-228). Each skill class holds only config, description
 * and what the UI reads; its behaviour is the interaction bound here.
 */
@Module
public interface MageInteractions {

    @Binds
    @IntoSet
    SkillInteraction<?> defensiveAura(DefensiveAuraInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> fireBlast(FireBlastInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> fissure(FissureInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> icePrison(IcePrisonInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> lightningOrb(LightningOrbInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> rupture(RuptureInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> blizzard(BlizzardInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> blockToss(BlockTossInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> inferno(InfernoInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> pestilence(PestilenceInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> staticLazer(StaticLazerInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> swarm(SwarmInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> arcticArmour(ArcticArmourInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> glacialBlade(GlacialBladeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> holyLight(HolyLightInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> immolate(ImmolateInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> magmaBlade(MagmaBladeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> moltenShield(MoltenShieldInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> nullBlade(NullBladeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> rootingAxe(RootingAxeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> voidSkill(VoidInteraction interaction);
}
