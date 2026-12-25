package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.Value;

/**
 * Every structure of a build that holds a set of them, row by row. Sent to everyone who enters the build and whenever
 * a plot changes. Whoever asks for it gets it at once, and again when the server has looked at all of them for changes.
 */
@Value
public class Structures {

    String build;
    /** What kinds of structures there are, for a new plot. */
    List<String> groups;
    List<Structure> structures;
    boolean canPublish;

    @Value
    public static class Structure {

        /** Published the way it stands there. */
        public static final String PUBLISHED = "published";
        public static final String CHANGED = "changed";
        public static final String NEW = "new";
        /** Can't be published, since nothing says where it goes when it is placed. */
        public static final String NO_ANCHOR = "no-anchor";
        /** Can't be published, since players wouldn't see one of its models. */
        public static final String NO_MODEL = "no-model";

        /** What {@link EnterStructure} names it by. */
        String id;
        String name;
        /** The title of the row its plot is in. */
        String row;
        /** Null until the server has looked at it. */
        String state;
        /** Null unless that is its state. */
        MissingModel missingModel;
        /** The corners of its plot. The blocks at both are part of it. */
        int minX;
        int minY;
        int minZ;
        int maxX;
        int maxY;
        int maxZ;
    }
}
