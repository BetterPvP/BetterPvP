package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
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

import java.util.List;

/**
 * Every mage skill. A skill that is not listed here is never loaded.
 */
@Singleton
public final class MageSkills {

    @Getter
    private final List<Skill> skills;

    @Inject
    MageSkills(DefensiveAura defensiveAura,
            FireBlast fireBlast,
            Fissure fissure,
            IcePrison icePrison,
            LightningOrb lightningOrb,
            Rupture rupture,
            ArcticArmour arcticArmour,
            GlacialBlade glacialBlade,
            HolyLight holyLight,
            Immolate immolate,
            MagmaBlade magmaBlade,
            MoltenShield moltenShield,
            NullBlade nullBlade,
            RootingAxe rootingAxe,
            Void voidSkill,
            Blizzard blizzard,
            BlockToss blockToss,
            Inferno inferno,
            Pestilence pestilence,
            StaticLazer staticLazer,
            Swarm swarm) {
        this.skills = List.of(defensiveAura, fireBlast, fissure, icePrison, lightningOrb, rupture, arcticArmour,
                glacialBlade, holyLight, immolate, magmaBlade, moltenShield, nullBlade, rootingAxe, voidSkill, blizzard,
                blockToss, inferno, pestilence, staticLazer, swarm);
    }

}
