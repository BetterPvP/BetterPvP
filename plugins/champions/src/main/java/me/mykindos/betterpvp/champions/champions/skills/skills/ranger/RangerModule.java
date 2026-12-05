package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;

import java.util.Set;

/**
 * Everything the Ranger wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {RangerInteractions.class, RangerOverrides.class})
public interface RangerModule {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> rangerAugments() {
        return Set.copyOf(RangerAugments.all());
    }
}
