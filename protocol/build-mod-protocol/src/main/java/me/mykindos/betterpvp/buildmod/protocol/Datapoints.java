package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.Value;

/**
 * The datapoints of the build the player is in. Sent when they enter it and when they ask. A build with many comes in
 * several of these.
 */
@Value
public class Datapoints {

    /** What fits in one message. */
    public static final int MOST = 1000;

    /** Whether the list starts again with this one. */
    boolean first;
    List<Datapoint> datapoints;
}
