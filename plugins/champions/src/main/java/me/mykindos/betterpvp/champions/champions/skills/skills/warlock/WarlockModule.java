package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;

import java.util.Set;

/**
 * Everything the Warlock wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {WarlockInteractions.class, WarlockOverrides.class})
public interface WarlockModule {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> warlockAugments() {
        return Set.copyOf(WarlockAugments.all());
    }
}
