package me.mykindos.betterpvp.champions.champions.skills.interaction;

import dagger.Module;
import dagger.multibindings.Multibinds;

import java.util.Set;

/**
 * Declares the sets {@link SkillChainProvider} reads, so they exist while nothing is bound into them yet. Skill ports
 * (CLANS-227) bind {@link SkillInteractionBinding}s and the override framework (CLANS-219) binds
 * {@link SkillChainOverride}s.
 */
@Module
public interface SkillInteractionModule {

    @Multibinds
    Set<SkillInteractionBinding> skillInteractions();

    @Multibinds
    Set<SkillChainOverride> skillChainOverrides();
}
