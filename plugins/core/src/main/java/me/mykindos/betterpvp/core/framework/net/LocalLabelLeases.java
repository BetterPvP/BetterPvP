package me.mykindos.betterpvp.core.framework.net;

import me.mykindos.betterpvp.core.Core;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Labels for a network of one. The server is the only one there is, so its configured name is its label.
 */
public class LocalLabelLeases implements LabelLeases {

    @Override
    public @NotNull Duration lease() {
        return Duration.ofMinutes(1);
    }

    @Override
    public @NotNull String claim(@NotNull String role, @NotNull String server) {
        return server;
    }

    @Override
    public boolean renew(@NotNull String label, @NotNull String role, @NotNull String server) {
        return true;
    }

    @Override
    public @NotNull Optional<String> holder(@NotNull String label) {
        final String server = Core.getCurrentRealm().getServer().getName();
        return label.equals(server) ? Optional.of(server) : Optional.empty();
    }

    @Override
    public void release(@NotNull String label, @NotNull String server) {
    }

    /** Empty, since the server's own name is its label. */
    @Override
    public @NotNull Map<String, String> labelsByServer() {
        return Map.of();
    }
}
