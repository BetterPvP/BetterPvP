package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;

import java.util.Set;

/**
 * Everything the Knight wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {KnightInteractions.class, KnightOverrides.class})
public interface KnightModule {

    @Provides
    @ElementsIntoSet
    static Set<SkillAugment> knightAugments() {
        return Set.copyOf(KnightAugments.all());
    }
}
