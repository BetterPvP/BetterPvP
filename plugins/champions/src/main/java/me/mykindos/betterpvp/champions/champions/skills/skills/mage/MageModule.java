package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;

import java.util.Set;

/**
 * Everything the Mage wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {MageInteractions.class, MageOverrides.class})
public interface MageModule {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> mageAugments() {
        return Set.copyOf(MageAugments.all());
    }
}
