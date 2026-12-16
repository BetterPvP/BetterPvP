package me.mykindos.betterpvp.champions.champions.skills.level;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.item.augment.AugmentLevelModifier;

/**
 * The {@link SkillLevelModifier}s Champions binds. Other modules add their own the same way.
 */
@Module
public interface SkillLevelModule {

    @Binds
    @IntoSet
    SkillLevelModifier boosterWeapon(BoosterWeaponLevelModifier modifier);

    @Binds
    @IntoSet
    SkillLevelModifier skillBoostEffect(SkillBoostEffectLevelModifier modifier);

    @Binds
    @IntoSet
    SkillLevelModifier augments(AugmentLevelModifier modifier);

}
