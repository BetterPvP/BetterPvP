package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.Value;

/** What builders uploaded, the newest first. The server keeps few enough to send them at once. */
@Value
public class Uploads {

    List<Upload> uploads;
    /** Whether this player may delete them. */
    boolean canDelete;

    @Value
    public static class Upload {

        public static final String SCHEMATIC = "schematic";
        public static final String WORLD = "world";

        /** What {@link LoadUpload} names it by. Two uploads can have the same name. */
        String id;
        String name;
        String kind;
        long size;
    }
}
