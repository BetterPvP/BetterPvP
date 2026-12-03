package me.mykindos.betterpvp.placement;

/** How much more a server can take, from its heap and tick time. */
public enum Fullness {
    /** Takes new players, sites and transfers. */
    OPEN,
    /** Keeps what it hosts and takes players into it, but nothing new. */
    SOFT_FULL,
    /** Takes no players at all. */
    HARD_FULL
}
