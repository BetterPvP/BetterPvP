package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.DefensiveAura;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FireBlast;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.Fissure;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.IcePrison;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.LightningOrb;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.Rupture;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.ArcticArmour;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.GlacialBlade;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.HolyLight;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.Immolate;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.MagmaBlade;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.MoltenShield;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.NullBlade;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.RootingAxe;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.Void;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.Blizzard;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.BlockToss;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.Inferno;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.Pestilence;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.StaticLazer;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.Swarm;

/**
 * Every mage skill. A skill that is not bound here is never loaded.
 */
@Module
public interface MageSkillsModule {

    @Binds @IntoSet Skill defensiveAura(DefensiveAura skill);
    @Binds @IntoSet Skill fireBlast(FireBlast skill);
    @Binds @IntoSet Skill fissure(Fissure skill);
    @Binds @IntoSet Skill icePrison(IcePrison skill);
    @Binds @IntoSet Skill lightningOrb(LightningOrb skill);
    @Binds @IntoSet Skill rupture(Rupture skill);
    @Binds @IntoSet Skill arcticArmour(ArcticArmour skill);
    @Binds @IntoSet Skill glacialBlade(GlacialBlade skill);
    @Binds @IntoSet Skill holyLight(HolyLight skill);
    @Binds @IntoSet Skill immolate(Immolate skill);
    @Binds @IntoSet Skill magmaBlade(MagmaBlade skill);
    @Binds @IntoSet Skill moltenShield(MoltenShield skill);
    @Binds @IntoSet Skill nullBlade(NullBlade skill);
    @Binds @IntoSet Skill rootingAxe(RootingAxe skill);
    @Binds @IntoSet Skill voidSkill(Void skill);
    @Binds @IntoSet Skill blizzard(Blizzard skill);
    @Binds @IntoSet Skill blockToss(BlockToss skill);
    @Binds @IntoSet Skill inferno(Inferno skill);
    @Binds @IntoSet Skill pestilence(Pestilence skill);
    @Binds @IntoSet Skill staticLazer(StaticLazer skill);
    @Binds @IntoSet Skill swarm(Swarm skill);

}
