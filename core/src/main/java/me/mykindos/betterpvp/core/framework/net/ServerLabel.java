package me.mykindos.betterpvp.core.framework.net;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.agones.GameServerSdk;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The short name people see for this server, such as {@code camp-1}, held for as long as the server runs.
 * <p>
 * Players and staff see the label, while the network still routes by the server's own name. Until a label is
 * claimed, and whenever none can be, the server's own name stands in.
 */
@Singleton
@CustomLog
public class ServerLabel {

    private final NetworkLayer network;
    private final RoleGate roleGate;
    private final GameServerSdk sdk;
    private final ScheduledExecutorService renewer = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().name("server-label").daemon().factory());

    private LabelLeases leases;
    private volatile String label;

    @Inject
    public ServerLabel(@NotNull NetworkLayer network, @NotNull RoleGate roleGate, @NotNull GameServerSdk sdk) {
        this.network = network;
        this.roleGate = roleGate;
        this.sdk = sdk;
    }

    /** This server's label, or its own name while it holds none. */
    public @NotNull String get() {
        final String held = label;
        return held == null ? server() : held;
    }

    /** Takes a label and keeps renewing it. Blocks while the first claim is made. */
    public synchronized void claim() {
        if (leases != null) {
            return;
        }
        leases = network.labels();
        tryClaim();

        final long period = Math.max(1, leases.lease().toMillis() / 3);
        renewer.scheduleWithFixedDelay(this::renew, period, period, TimeUnit.MILLISECONDS);
    }

    /** Stops renewing and frees the label for the next server. */
    public synchronized void release() {
        renewer.shutdownNow();
        final String held = label;
        if (leases == null || held == null) {
            return;
        }

        try {
            leases.release(held, server());
            log.info("Released the server label {}", held).submit();
        } catch (IOException exception) {
            log.warn("Could not release the server label {}, it frees itself once its lease runs out", held,
                    exception).submit();
        }
        label = null;
    }

    /**
     * The server a label names, or {@code name} itself when no server holds that label, since staff may give a
     * server's own name. Blocks on the network.
     */
    public @NotNull String resolve(@NotNull String name) throws IOException {
        return network.labels().holder(name.toLowerCase(Locale.ROOT)).orElse(name);
    }

    private synchronized void renew() {
        final String held = label;
        if (held == null) {
            tryClaim();
            return;
        }

        try {
            if (!leases.renew(held, role(), server())) {
                log.warn("Another server took the label {}, claiming a new one", held).submit();
                label = null;
                tryClaim();
            }
        } catch (IOException exception) {
            log.warn("Could not renew the server label {}, keeping it and trying again", held, exception).submit();
        }
    }

    private void tryClaim() {
        try {
            label = leases.claim(role(), server());
            log.info("This server is {} on the network ({})", label, server()).submit();
            sdk.setLabel("label", label);
        } catch (IOException exception) {
            log.warn("Could not claim a server label, showing {} until one can be", server(), exception).submit();
        }
    }

    private @NotNull String role() {
        return roleGate.getRole().getId();
    }

    private @NotNull String server() {
        return Core.getCurrentRealm().getServer().getName();
    }
}
