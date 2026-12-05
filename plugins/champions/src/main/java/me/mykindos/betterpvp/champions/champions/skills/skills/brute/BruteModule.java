package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;

import java.util.Set;

/**
 * Everything the Brute wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {BruteInteractions.class, BruteOverrides.class})
public interface BruteModule {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> bruteAugments() {
        return Set.copyOf(BruteAugments.all());
    }
}
