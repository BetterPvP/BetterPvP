package me.mykindos.betterpvp.champions.item.augment;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import dagger.multibindings.Multibinds;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainListener;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainOverride;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModifier;

import java.util.Set;

/**
 * Wires the behaviour override framework (CLANS-219) into the skill chains: {@link AugmentSkillOverrides} is the
 * {@link SkillChainOverride} that reads players' sockets, and declares the {@link SkillOverride} set each override
 * augment binds its behaviour into ({@code @Binds @IntoSet SkillOverride}), so it exists while none is bound. An
 * override's own numbers reach the stat lookup through {@link OverrideStatModifier}. The chains tell
 * {@link AugmentResolver} when a player's loadout changes, so its cache clears on the same triggers.
 */
@Module
public interface SkillOverrideModule {

    @Multibinds
    Set<SkillOverride> skillOverrides();

    @Binds
    @IntoSet
    SkillChainOverride augmentOverrides(AugmentSkillOverrides overrides);

    @Binds
    @IntoSet
    SkillStatModifier overrideStats(OverrideStatModifier modifier);

    @Binds
    @IntoSet
    SkillChainListener augmentResolver(AugmentResolver resolver);
}
