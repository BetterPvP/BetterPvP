package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodBarrier;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Bloodshed;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Cleanse;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Clone;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.TormentedSoil;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.BloodCompass;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Bloodthirst;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Frailty;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Gravebind;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Impotence;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Siphon;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SoulBonds;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.BloodSphere;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Grasp;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Leech;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Wreath;

/**
 * Every warlock skill. A skill that is not bound here is never loaded.
 */
@Module
public interface WarlockSkillsModule {

    @Binds @IntoSet Skill bloodBarrier(BloodBarrier skill);
    @Binds @IntoSet Skill bloodshed(Bloodshed skill);
    @Binds @IntoSet Skill cleanse(Cleanse skill);
    @Binds @IntoSet Skill clone(Clone skill);
    @Binds @IntoSet Skill tormentedSoil(TormentedSoil skill);
    @Binds @IntoSet Skill bloodCompass(BloodCompass skill);
    @Binds @IntoSet Skill bloodthirst(Bloodthirst skill);
    @Binds @IntoSet Skill frailty(Frailty skill);
    @Binds @IntoSet Skill gravebind(Gravebind skill);
    @Binds @IntoSet Skill impotence(Impotence skill);
    @Binds @IntoSet Skill siphon(Siphon skill);
    @Binds @IntoSet Skill soulBonds(SoulBonds skill);
    @Binds @IntoSet Skill bloodSphere(BloodSphere skill);
    @Binds @IntoSet Skill grasp(Grasp skill);
    @Binds @IntoSet Skill leech(Leech skill);
    @Binds @IntoSet Skill wreath(Wreath skill);

}
