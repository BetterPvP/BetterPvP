package me.mykindos.betterpvp.network.protocol;

/**
 * Letting someone onto the build server for one visit.
 * <p>
 * A proxy publishes {@link #VISIT} carrying {@link #PLAYER} once the build server can take players. The proxy the player
 * is connected through lets them in once and sends them there, and every other proxy ignores it.
 */
public final class BuildMessages {

    /** The server role builders work on. Its servers are named after it, such as {@code build-7xk2p-9fj4d}. */
    public static final String ROLE = "build";

    public static final String VISIT = "build.visit";

    public static final String PLAYER = "player";

    private BuildMessages() {
    }
}
