package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import dagger.Module;

/**
 * Everything the Knight wires into Dagger: its skills' interactions, its augments, and the overrides that replace those
 * skills for a crystal's holder.
 */
@Module(includes = {KnightInteractions.class, KnightOverrides.class, KnightAugments.class})
public interface KnightModule {
}
