package me.mykindos.betterpvp.champions.item.augment;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.item.augment.override.GenericOverrides;
import me.mykindos.betterpvp.core.config.TypedConfig;

import java.util.Set;

/**
 * The augment framework: how overrides replace a skill's chain, the stat modifiers crystals add, and the augments and
 * overrides that apply to any skill with a matching tag. Skill-specific augments and overrides live with their class's
 * module.
 */
@Module(includes = {SkillOverrideModule.class, AugmentStatModule.class, GenericOverrides.class})
public interface AugmentsModule {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> genericAugments() {
        return Set.copyOf(GenericAugments.all());
    }

    @Provides
    @Singleton
    static TypedConfig<AugmentsConfig> augmentsConfig(Champions plugin, Set<SkillAugment> catalogue) {
        return TypedConfig.of(plugin, SkillAugmentRegistry.CONFIG, config -> AugmentsConfig.read(config, catalogue));
    }
}
