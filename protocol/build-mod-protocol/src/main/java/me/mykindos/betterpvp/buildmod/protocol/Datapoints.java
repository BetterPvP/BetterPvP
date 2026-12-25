package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.Value;

/**
 * The datapoints of the build the player is in. Sent when they enter it and when they ask. A build with many comes in
 * several of these.
 */
@Value
public class Datapoints {

    /** Whether the list starts again with this one. */
    boolean first;
    /** The ids of the types that the build can't do without, for what it is live as. */
    List<String> needed;
    List<Datapoint> datapoints;
}
