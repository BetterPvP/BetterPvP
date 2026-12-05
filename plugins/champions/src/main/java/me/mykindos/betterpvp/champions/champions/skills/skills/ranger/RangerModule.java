package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import dagger.Module;

/**
 * Everything the Ranger wires into Dagger: its skills' interactions, and the augment overrides that replace them for
 * a crystal's holder.
 */
@Module(includes = {RangerInteractions.class, RangerOverrides.class})
public interface RangerModule {
}
