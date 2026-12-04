package me.mykindos.betterpvp.champions.item.augment;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModifier;

/**
 * Feeds stat augments into every skill stat lookup (CLANS-217).
 */
@Module
public interface AugmentStatModule {

    @Binds
    @IntoSet
    SkillStatModifier augmentStats(AugmentStatModifier modifier);

}
