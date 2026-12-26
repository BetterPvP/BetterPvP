package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Value;
import me.mykindos.betterpvp.datapoint.Shape;

/** A place in a build that the game reads. */
@Value
public class Datapoint {

    /** The type of a model that stands in the build. It is part of the world and can't become a datapoint, or the other way round. */
    public static final String MODEL = "model";
    /** The type of a decoration that the game puts up by itself. */
    public static final String PROP = "prop";
    /** What a prop can have that a model has too. */
    private static final Set<String> LOOKS = Set.of("model", "skin", "size", "color", "idle");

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

    /** Whether this is a prop that is only there to look at, so that a {@link #MODEL} can take its place. */
    public boolean canBecomeModel() {
        return PROP.equals(type) && properties.containsKey("model") && LOOKS.containsAll(properties.keySet());
    }

    @Value
    @AllArgsConstructor
    public static class Position {

        double x;
        double y;
        double z;
        /** Where someone who stops here faces. For a {@link Shape#PATH} only. */
        float yaw;
        float pitch;

        public Position(double x, double y, double z) {
            this(x, y, z, 0, 0);
        }
    }
}
