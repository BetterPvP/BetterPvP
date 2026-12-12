package me.mykindos.betterpvp.champions.champions.skills.traits;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.traits.assassin.Blur;
import me.mykindos.betterpvp.champions.champions.skills.traits.knight.Resilience;
import me.mykindos.betterpvp.champions.champions.skills.traits.warlock.SoulHarvest;

/**
 * Every role trait. A trait that is not bound here is never loaded.
 */
@Module
public interface TraitSkillsModule {

    @Binds @IntoSet Skill blur(Blur skill);
    @Binds @IntoSet Skill resilience(Resilience skill);
    @Binds @IntoSet Skill soulHarvest(SoulHarvest skill);

}
