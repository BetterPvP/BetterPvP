package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.Value;

/** Part of the list of builds, in answer to {@link FindBuilds}. */
@Value
public class BuildPage {

    /** The search this answers. */
    String search;
    /** Where in the results this page starts. */
    int offset;
    /** How many builds match in all. */
    int total;
    /** How many of those are live. They come first. */
    int live;
    /** Another number when the results changed or are in another order, so that pages of the two don't get mixed. */
    int order;
    /** The build the player is in, or the id of the uploaded world. Null when they are in neither. */
    String here;
    List<Build> builds;

    @Value
    public static class Build {

        String name;
        /** Who is in it now. */
        List<String> people;
        /** Whether players see it, as one of the places of the game. */
        boolean live;
        /** Whether it holds a set of structures, each on its own plot. */
        boolean structures;
        /** When its picture was taken, in milliseconds. 0 without one. */
        long pictured;
    }
}
