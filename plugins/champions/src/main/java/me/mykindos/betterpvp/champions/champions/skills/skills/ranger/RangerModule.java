package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import dagger.Module;

/**
 * Everything the Ranger wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {RangerInteractions.class, RangerOverrides.class, RangerAugments.class})
public interface RangerModule {
}
