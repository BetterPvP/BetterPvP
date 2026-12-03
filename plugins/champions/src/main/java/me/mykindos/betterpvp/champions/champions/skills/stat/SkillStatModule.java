package me.mykindos.betterpvp.champions.champions.skills.stat;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.Multibinds;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.core.config.TypedConfig;

import java.util.Set;

/**
 * Declares the set of {@link SkillStatModifier}s, which starts empty, and the stat floors. Other modules, such as
 * augments, add their modifiers with {@code @Binds @IntoSet}.
 */
@Module
public interface SkillStatModule {

    @Multibinds
    Set<SkillStatModifier> statModifiers();

    @Provides
    @Singleton
    static TypedConfig<SkillStatFloors> statFloors(Champions plugin) {
        return TypedConfig.of(plugin, "config", SkillStatFloors::read);
    }

}
