package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

import dagger.Module;

/**
 * Everything the Mage wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {MageInteractions.class, MageOverrides.class, MageAugments.class})
public interface MageModule {
}
