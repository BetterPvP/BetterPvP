package me.mykindos.betterpvp.network.protocol;

/**
 * How a server tells the proxy that a kick means it is going away. A draining server kicks whoever is left with a
 * translatable reason keyed {@link #CLOSING}, whose fallback is the message a player would read. The proxy moves a
 * player kicked that way, or whose connection dropped, to another server, and passes any other kick on to the player.
 */
public final class ServerKicks {

    public static final String CLOSING = "betterpvp.network.server-closing";

    private ServerKicks() {
    }
}
