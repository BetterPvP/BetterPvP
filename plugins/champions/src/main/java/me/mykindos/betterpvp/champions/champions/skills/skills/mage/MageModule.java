package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

import dagger.Module;

/**
 * Everything the Mage wires into Dagger: its skills' interactions, and the augment overrides that replace them for
 * a crystal's holder.
 */
@Module(includes = {MageInteractions.class, MageOverrides.class})
public interface MageModule {
}
