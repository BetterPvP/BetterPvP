package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import dagger.Module;

/**
 * Everything the Assassin wires into Dagger: its skills' interactions, and the augment overrides that replace them for
 * a crystal's holder.
 */
@Module(includes = {AssassinInteractions.class, AssassinOverrides.class})
public interface AssassinModule {
}
