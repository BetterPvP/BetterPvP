package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import dagger.Module;

/**
 * Everything the Brute wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {BruteInteractions.class, BruteOverrides.class, BruteAugments.class})
public interface BruteModule {
}
