package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import dagger.Module;

/**
 * Everything the Warlock wires into Dagger: its skills' interactions, and the augment overrides that replace them for
 * a crystal's holder.
 */
@Module(includes = {WarlockInteractions.class, WarlockOverrides.class})
public interface WarlockModule {
}
