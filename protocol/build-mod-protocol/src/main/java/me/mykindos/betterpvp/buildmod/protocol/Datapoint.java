package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import java.util.Map;
import lombok.Value;
import me.mykindos.betterpvp.datapoint.Shape;

/** A place in a build that the game reads. */
@Value
public class Datapoint {

    /** The type of a model that stands in the build. It is part of the world and can't become a datapoint, or the other way round. */
    public static final String MODEL = "model";

    /** Null for one that isn't placed yet. */
    String id;
    /** The id of its type. Null when it has none, and then nothing but {@link #name} says what it is. */
    String type;
    /** What it is saved as. The server makes it up for one with a type. */
    String name;
    Shape shape;
    /**
     * One for a point, two or more for a path. A box has two opposite corners, and the blocks at both are part of it. A
     * polygon is made of boxes, so it has two for each.
     */
    List<Position> positions;
    /** Where it faces. For a {@link Shape#PERSPECTIVE} only. */
    float yaw;
    float pitch;
    /** What is filled in, by key. One that is only there or not has an empty value. */
    Map<String, String> properties;

    @Value
    public static class Position {

        double x;
        double y;
        double z;
    }
}
