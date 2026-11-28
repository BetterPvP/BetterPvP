package me.mykindos.betterpvp.placement;

/** How loaded each game server is. */
public interface ServerLoads {

    /** A server with no recent report is {@link Fullness#OPEN}. */
    Fullness fullness(String server);
}
