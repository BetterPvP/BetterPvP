package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import dagger.Module;

/**
 * Everything the Brute wires into Dagger: its skills' interactions, and the augment overrides that replace them for
 * a crystal's holder.
 */
@Module(includes = {BruteInteractions.class, BruteOverrides.class})
public interface BruteModule {
}
