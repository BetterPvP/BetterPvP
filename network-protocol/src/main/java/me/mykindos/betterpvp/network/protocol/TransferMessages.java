package me.mykindos.betterpvp.network.protocol;

/**
 * Moving a player to another server.
 * <p>
 * A server publishes {@link #TRANSFER} carrying {@link #PLAYER} and {@link #SERVER}. The proxy the player is connected
 * through sends them there, and every other proxy ignores it.
 */
public final class TransferMessages {

    public static final String TRANSFER = "player.transfer";

    public static final String PLAYER = "player";
    public static final String SERVER = "server";

    private TransferMessages() {
    }
}
