package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import dagger.Module;

/**
 * Everything the Warlock wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {WarlockInteractions.class, WarlockOverrides.class, WarlockAugments.class})
public interface WarlockModule {
}
