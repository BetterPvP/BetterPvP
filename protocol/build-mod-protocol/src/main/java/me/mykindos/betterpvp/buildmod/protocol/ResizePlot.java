package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Moves one side of a plot. The blocks stay where they are. */
@Value
public class ResizePlot {

    /** The {@link Structures.Structure#getId()} of its structure. */
    String id;
    Side side;
    /** How many blocks further out, or less than zero for further in. */
    int amount;

    public enum Side {
        NORTH, SOUTH, WEST, EAST, UP, DOWN
    }
}
