package me.mykindos.betterpvp.datapoint;

/** How a datapoint is drawn. Mapper has a region type for each, and calls a box a cuboid. */
public enum Shape {
    POINT,
    /** A point that faces somewhere. */
    PERSPECTIVE,
    BOX,
    POLYGON,
    PATH
}
