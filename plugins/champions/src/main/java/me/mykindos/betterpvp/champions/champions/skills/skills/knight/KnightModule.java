package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import dagger.Module;

/**
 * Everything the Knight wires into Dagger: its skills' interactions, and the augment overrides that replace them for
 * a crystal's holder.
 */
@Module(includes = {KnightInteractions.class, KnightOverrides.class})
public interface KnightModule {
}
