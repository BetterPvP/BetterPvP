package me.mykindos.betterpvp.buildserver;

import java.time.Instant;
import lombok.Value;
import org.jetbrains.annotations.Nullable;

/** A version of a world in the asset store. */
@Value
class PublishedWorld {

    String id;
    String world;
    Instant time;
    /** The build it was published from. Null when it came from elsewhere. */
    @Nullable String build;
}
