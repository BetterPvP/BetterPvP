package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.Agility;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WindBurst;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WolfsFury;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ExplosiveArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.LevitatingShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.MarkOfTheWolf;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.NapalmArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.RopedArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.StormSphere;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TetherShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TriShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BarbedArrows;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Barrage;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BioticQuiver;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Farshot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.HeavyArrows;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.HuntersThrill;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Kinetics;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Longshot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Precision;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Sharpshooter;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.VitalitySpores;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.Bullseye;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.Disengage;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WindDagger;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WolfsPounce;

/**
 * Every ranger skill. A skill that is not bound here is never loaded.
 */
@Module
public interface RangerSkillsModule {

    @Binds @IntoSet Skill agility(Agility skill);
    @Binds @IntoSet Skill windBurst(WindBurst skill);
    @Binds @IntoSet Skill wolfsFury(WolfsFury skill);
    @Binds @IntoSet Skill explosiveArrow(ExplosiveArrow skill);
    @Binds @IntoSet Skill levitatingShot(LevitatingShot skill);
    @Binds @IntoSet Skill markOfTheWolf(MarkOfTheWolf skill);
    @Binds @IntoSet Skill napalmArrow(NapalmArrow skill);
    @Binds @IntoSet Skill ropedArrow(RopedArrow skill);
    @Binds @IntoSet Skill stormSphere(StormSphere skill);
    @Binds @IntoSet Skill tetherShot(TetherShot skill);
    @Binds @IntoSet Skill triShot(TriShot skill);
    @Binds @IntoSet Skill barbedArrows(BarbedArrows skill);
    @Binds @IntoSet Skill barrage(Barrage skill);
    @Binds @IntoSet Skill bioticQuiver(BioticQuiver skill);
    @Binds @IntoSet Skill farshot(Farshot skill);
    @Binds @IntoSet Skill heavyArrows(HeavyArrows skill);
    @Binds @IntoSet Skill huntersThrill(HuntersThrill skill);
    @Binds @IntoSet Skill kinetics(Kinetics skill);
    @Binds @IntoSet Skill longshot(Longshot skill);
    @Binds @IntoSet Skill precision(Precision skill);
    @Binds @IntoSet Skill sharpshooter(Sharpshooter skill);
    @Binds @IntoSet Skill vitalitySpores(VitalitySpores skill);
    @Binds @IntoSet Skill bullseye(Bullseye skill);
    @Binds @IntoSet Skill disengage(Disengage skill);
    @Binds @IntoSet Skill windDagger(WindDagger skill);
    @Binds @IntoSet Skill wolfsPounce(WolfsPounce skill);

}
