package me.mykindos.betterpvp.core.framework.net;

import lombok.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Why a player was sent to another server: the instance they are for, and where in it they should land. A direct
 * arrival is for the server itself, such as staff sent with {@code /server}, and the server puts them nowhere.
 */
@Value
public class Arrival {

    @NotNull RemoteInstance instance;
    /** A named landing the destination site resolves, instead of its usual arrival point. Null for the usual one. */
    @Nullable String landing;
    /** Whether a seat was held in the directory for this player while they travelled, to be given up on arrival. */
    boolean seated;
    /** Whether the player was sent to the server rather than to a site on it. */
    boolean direct;

    public Arrival(@NotNull RemoteInstance instance, @Nullable String landing, boolean seated, boolean direct) {
        this.instance = instance;
        this.landing = landing;
        this.seated = seated;
        this.direct = direct;
    }

    public Arrival(@NotNull RemoteInstance instance, @Nullable String landing, boolean seated) {
        this(instance, landing, seated, false);
    }

    /** An arrival that held no seat on the way. */
    public Arrival(@NotNull RemoteInstance instance, @Nullable String landing) {
        this(instance, landing, false);
    }

    /** A player sent to {@code server} itself, for no site. */
    public static @NotNull Arrival direct(@NotNull String server) {
        return new Arrival(new RemoteInstance(new UUID(0L, 0L), "", 0L, server, "", true, 0), null, false, true);
    }
}
