package me.mykindos.betterpvp.network.protocol;

/**
 * Telling a game server that its fleet has moved on to a newer version.
 * <p>
 * Placement publishes topic {@link #OUTDATED} carrying {@link #SERVER}, the GameServer name, for every server whose
 * GameServerSet differs from the one matching its fleet's template, once that one has servers to take its players. It
 * repeats it every few seconds while the server runs. The named server counts down, moves its players to servers of
 * the same role on the new version and stops. A proxy is told the same way, one at a time, and disconnects its players
 * so they reconnect through a current proxy. Placement gives an outdated server nothing new.
 */
public final class RolloutMessages {

    public static final String OUTDATED = "server.outdated";

    public static final String SERVER = "server";

    private RolloutMessages() {
    }
}
