package me.mykindos.betterpvp.champions.item.augment;

import dagger.Module;
import me.mykindos.betterpvp.champions.item.augment.override.GenericOverrides;

/**
 * The augment framework: how overrides replace a skill's chain, the stat modifiers crystals add, and the overrides
 * that apply to any skill with a matching tag. Skill-specific overrides live with their class's module.
 */
@Module(includes = {SkillOverrideModule.class, AugmentStatModule.class, GenericOverrides.class})
public interface AugmentsModule {
}
