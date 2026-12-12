package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.Skill;

/**
 * Every global skill. A skill that is not bound here is never loaded.
 */
@Module
public interface GlobalSkillsModule {

    @Binds @IntoSet Skill breakFall(BreakFall skill);
    @Binds @IntoSet Skill energyPool(EnergyPool skill);
    @Binds @IntoSet Skill fastRecovery(FastRecovery skill);
    @Binds @IntoSet Skill levelField(LevelField skill);
    @Binds @IntoSet Skill swim(Swim skill);
    @Binds @IntoSet Skill tranquility(Tranquility skill);

}
