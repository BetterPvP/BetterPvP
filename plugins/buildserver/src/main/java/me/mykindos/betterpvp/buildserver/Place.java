package me.mykindos.betterpvp.buildserver;

import java.util.List;
import lombok.Value;

/** Somewhere in the game that a build can go live as. The plugin the place belongs to names it. */
@Value
class Place {

    /** What builders call it. */
    String name;
    /** The world it is in the asset store. */
    String world;
    /** The names of the datapoints it can't do without. */
    List<String> datapoints;
}
