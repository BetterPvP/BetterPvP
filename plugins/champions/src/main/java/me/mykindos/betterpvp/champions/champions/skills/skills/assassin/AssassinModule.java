package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;

import java.util.Set;

/**
 * Everything the Assassin wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {AssassinInteractions.class, AssassinOverrides.class})
public interface AssassinModule {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> assassinAugments() {
        return Set.copyOf(AssassinAugments.all());
    }
}
