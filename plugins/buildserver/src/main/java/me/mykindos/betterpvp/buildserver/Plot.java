package me.mykindos.betterpvp.buildserver;

import lombok.Value;

/** Where a structure stands in the world of its set. Everything in the box belongs to the structure, both corners included. */
@Value
class Plot {

    /** The structure's file without its ending, such as {@code camps/great_hall_1}. */
    String structure;
    /** What the structure is published in, such as {@code camps/great_hall}. */
    String asset;
    int minX;
    int minY;
    int minZ;
    int maxX;
    int maxY;
    int maxZ;

    /** Whether there are fewer blocks between two plots than the gap, whatever their heights. */
    boolean isNear(Plot other, int gap) {
        return minX <= other.maxX + gap && other.minX <= maxX + gap && minZ <= other.maxZ + gap && other.minZ <= maxZ + gap;
    }
}
