package me.mykindos.betterpvp.core.framework.net;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Hands out short server labels such as {@code camp-1}, each to one server at a time.
 * <p>
 * A label is leased. Its holder renews it well inside {@link #lease()}, and a label nobody renews becomes free again
 * once the lease runs out. Every call may block on the network and throws when the store cannot be reached.
 */
public interface LabelLeases {

    /** How long a label stays held after its last renewal. */
    @NotNull Duration lease();

    /**
     * Takes the label this server already holds for the role, or else the lowest free one.
     *
     * @return the label, which this server now holds
     */
    @NotNull String claim(@NotNull String role, @NotNull String server) throws IOException;

    /**
     * Extends the lease on a label, taking it back if the store forgot it.
     *
     * @return false when another server holds it now, so this server has to claim another
     */
    boolean renew(@NotNull String label, @NotNull String role, @NotNull String server) throws IOException;

    /** The server holding a label, or empty when nobody does. */
    @NotNull Optional<String> holder(@NotNull String label) throws IOException;

    /** Frees a label this server holds. Does nothing if another server holds it. */
    void release(@NotNull String label, @NotNull String server) throws IOException;

    /** The label each server holds, keyed by the server's own name. */
    @NotNull Map<String, String> labelsByServer() throws IOException;

}
