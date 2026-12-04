package me.mykindos.betterpvp.champions.champions.skills.interaction;

import dagger.Module;
import dagger.multibindings.Multibinds;

import java.util.Set;

/**
 * Declares the sets {@link SkillChainProvider} reads, so they exist even when nothing is bound into them. Each role's
 * module binds its skills' {@link SkillInteraction}s, and the override framework (CLANS-219) binds its
 * {@link SkillChainOverride}.
 */
@Module
public interface SkillInteractionModule {

    @Multibinds
    Set<SkillInteraction<?>> skillInteractions();

    @Multibinds
    Set<SkillChainOverride> skillChainOverrides();
}
