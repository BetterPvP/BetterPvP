package me.mykindos.betterpvp.buildserver;

import lombok.Value;

/** Somewhere in the game that a build can go live as. The plugin the place belongs to names it. */
@Value
class Place {

    /** What builders call it. */
    String name;
    /** The world it is in the asset store. */
    String world;
}
