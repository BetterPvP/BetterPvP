package me.mykindos.betterpvp.core.framework.net;

import lombok.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Why a player was sent to another server: the instance they are for, and where in it they should land. */
@Value
public class Arrival {

    @NotNull RemoteInstance instance;
    /** A named landing the destination site resolves, instead of its usual arrival point. Null for the usual one. */
    @Nullable String landing;
    /** Whether a seat was held in the directory for this player while they travelled, to be given up on arrival. */
    boolean seated;

    public Arrival(@NotNull RemoteInstance instance, @Nullable String landing, boolean seated) {
        this.instance = instance;
        this.landing = landing;
        this.seated = seated;
    }

    /** An arrival that held no seat on the way. */
    public Arrival(@NotNull RemoteInstance instance, @Nullable String landing) {
        this(instance, landing, false);
    }
}
