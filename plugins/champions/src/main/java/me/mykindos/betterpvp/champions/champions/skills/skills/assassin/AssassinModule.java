package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import dagger.Module;

/**
 * Everything the Assassin wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {AssassinInteractions.class, AssassinOverrides.class, AssassinAugments.class})
public interface AssassinModule {
}
