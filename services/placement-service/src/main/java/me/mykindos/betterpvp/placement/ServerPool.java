package me.mykindos.betterpvp.placement;

import lombok.Value;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/** The game servers a role runs on, how much room each has, and how to get another. */
public interface ServerPool {

    /** Running servers of a role that are taking sites, with their free slots. */
    List<Slots> servers(String role) throws IOException;

    /** Brings one more server of a role into use, answering its name, or empty if none could be had. */
    Optional<String> allocate(String role) throws IOException;

    /** Whether {@link #allocate} starts a server of this role when it has none to give. */
    default boolean startsOnDemand(String role) throws IOException {
        return false;
    }

    /** Starts a server of a role that {@link #startsOnDemand}, unless one is starting or Ready already. */
    default void start(String role) throws IOException {
    }

    /**
     * Allocates one named server, if it is not already.
     *
     * @return false when no running server has that name
     */
    boolean allocateServer(String server) throws IOException;

    /**
     * Servers running an older version of their fleet, once the current version can take their players. Each should
     * move its players on and stop. Until then, {@link #servers} and {@link #allocate} keep using the older version.
     */
    default List<String> outdated() throws IOException {
        return List.of();
    }

    @Value
    class Slots {
        String server;
        int free;
    }
}
