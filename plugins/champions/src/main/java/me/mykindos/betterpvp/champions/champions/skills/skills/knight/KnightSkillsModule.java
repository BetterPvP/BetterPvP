package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BullsCharge;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.MagneticAxe;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.ShieldSmash;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.UnstoppableForce;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.Upheaval;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Cleave;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Deflection;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Fortitude;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.HoldPosition;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Rally;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Sacrifice;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Swordsmanship;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Thorns;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Vengeance;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.Battlebind;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.DefensiveStance;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.HiltSmash;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.Ride;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.Riposte;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.VanguardsMight;

/**
 * Every knight skill. A skill that is not bound here is never loaded.
 */
@Module
public interface KnightSkillsModule {

    @Binds @IntoSet Skill bullsCharge(BullsCharge skill);
    @Binds @IntoSet Skill magneticAxe(MagneticAxe skill);
    @Binds @IntoSet Skill shieldSmash(ShieldSmash skill);
    @Binds @IntoSet Skill unstoppableForce(UnstoppableForce skill);
    @Binds @IntoSet Skill upheaval(Upheaval skill);
    @Binds @IntoSet Skill cleave(Cleave skill);
    @Binds @IntoSet Skill deflection(Deflection skill);
    @Binds @IntoSet Skill fortitude(Fortitude skill);
    @Binds @IntoSet Skill holdPosition(HoldPosition skill);
    @Binds @IntoSet Skill rally(Rally skill);
    @Binds @IntoSet Skill sacrifice(Sacrifice skill);
    @Binds @IntoSet Skill swordsmanship(Swordsmanship skill);
    @Binds @IntoSet Skill thorns(Thorns skill);
    @Binds @IntoSet Skill vengeance(Vengeance skill);
    @Binds @IntoSet Skill battlebind(Battlebind skill);
    @Binds @IntoSet Skill defensiveStance(DefensiveStance skill);
    @Binds @IntoSet Skill hiltSmash(HiltSmash skill);
    @Binds @IntoSet Skill ride(Ride skill);
    @Binds @IntoSet Skill riposte(Riposte skill);
    @Binds @IntoSet Skill vanguardsMight(VanguardsMight skill);

}
