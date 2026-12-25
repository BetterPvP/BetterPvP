package me.mykindos.betterpvp.buildserver;

import java.time.Instant;
import lombok.Value;
import org.jetbrains.annotations.Nullable;

/** A version of a world, or of the files of a structure or of models, in the asset store. */
@Value
class AssetVersion {

    static final String WORLD = "world";
    static final String STRUCTURE = "structure";
    static final String MODEL = "model";

    String id;
    String asset;
    String type;
    Instant time;
    /** The build it was published from. Null when it came from elsewhere. */
    @Nullable String build;
}
