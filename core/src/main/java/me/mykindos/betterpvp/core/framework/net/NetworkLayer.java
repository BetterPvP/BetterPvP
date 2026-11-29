package me.mykindos.betterpvp.core.framework.net;

import com.google.inject.Inject;
import com.google.inject.Provider;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.network.protocol.DirectoryKeys;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Resolves each network seam once, from config, and holds what it resolved.
 * <p>
 * Every seam is chosen the same way: a name from config, looked up in {@link NetworkTransports}. The names that ship
 * are {@code nats}, {@code local}, {@code service} and {@code directory}, and anything
 * another network registers stands beside them on equal terms. This is the only class that chooses, so joining a
 * different network is a registration and a config
 * value, never an edit to whatever is using a seam.
 */
@Singleton
@CustomLog
public class NetworkLayer {

    public static final String NATS = "nats";
    public static final String LOCAL = "local";

    private final Core core;
    private final NetworkTransports transports;
    private final NatsConnection nats;

    private volatile MessageBus bus;
    private volatile SiteDirectory directory;
    private volatile PlayerTransfer transfer;
    private volatile SiteHosts hosts;
    private volatile LabelLeases labels;
    private volatile LabelLeases duties;

    @Inject
    public NetworkLayer(@NotNull Core core, @NotNull NetworkTransports transports, @NotNull NatsConnection nats,
                        @NotNull Provider<LocalSiteDirectory> localDirectory) {
        this.core = core;
        this.transports = transports;
        this.nats = nats;

        // What ships, registered the same way anything else would be. A factory answering null means that
        // implementation cannot run here, which is how NATS withdraws when it is not configured.
        transports.registerBus(NATS, () -> nats.isUsable() ? startedNatsBus() : null);
        transports.registerBus(LOCAL, () -> new LocalMessageBus(NetworkLayer::serverName));
        transports.registerDirectory(LOCAL, localDirectory::get);
        transports.registerDirectory(NATS, () -> nats.isUsable()
                ? NatsSiteDirectory.open(nats.getConnection(), nats.prefix(), nats.replicas(), NetworkLayer::serverName)
                : null);
        // The proxies listen on NATS for transfers, so a bus of any other kind reaches no proxy.
        transports.registerTransfer(NATS, () -> nats.isUsable() ? new BusPlayerTransfer(bus()) : null);
        transports.registerTransfer(LOCAL, LocalPlayerTransfer::new);
        // Placement runs beside NATS, so a network without NATS has no service to ask.
        transports.registerHosts("service", () -> nats.isUsable() ? new PlacementSiteHosts(bus()) : null);
        transports.registerHosts("directory", () -> new DirectorySiteHosts(directory()));
        transports.registerLabels(NATS, () -> nats.isUsable()
                ? NatsLabelLeases.open(nats.getConnection(), DirectoryKeys.labels(nats.prefix()), nats.replicas(),
                Duration.ofSeconds(30))
                : null);
        transports.registerLabels(LOCAL, LocalLabelLeases::new);
        transports.registerDuties(NATS, () -> nats.isUsable()
                ? NatsLabelLeases.open(nats.getConnection(), DirectoryKeys.duties(nats.prefix()), nats.replicas(),
                Duration.ofSeconds(30))
                : null);
        transports.registerDuties(LOCAL, LocalLabelLeases::new);
    }

    /** How servers talk to each other. */
    public @NotNull MessageBus bus() {
        if (bus == null) {
            synchronized (this) {
                if (bus == null) {
                    bus = choose("bus", transports::bus, List.of(NATS, LOCAL), "message bus");
                }
            }
        }
        return bus;
    }

    /** What instances exist across the network. */
    public @NotNull SiteDirectory directory() {
        if (directory == null) {
            synchronized (this) {
                if (directory == null) {
                    directory = choose("directory", transports::directory, List.of(NATS, LOCAL), "site directory");
                }
            }
        }
        return directory;
    }

    /** How a player gets from this server to another. */
    public @NotNull PlayerTransfer transfer() {
        if (transfer == null) {
            synchronized (this) {
                if (transfer == null) {
                    transfer = choose("transfer", transports::transfer, List.of(NATS, LOCAL), "player transfer");
                }
            }
        }
        return transfer;
    }

    /** Which server hosts a site. */
    public @NotNull SiteHosts hosts() {
        if (hosts == null) {
            synchronized (this) {
                if (hosts == null) {
                    hosts = choose("placement", transports::hosts, List.of("service", "directory"), "site host chooser");
                }
            }
        }
        return hosts;
    }

    /** Who holds which short server label. */
    public @NotNull LabelLeases labels() {
        if (labels == null) {
            synchronized (this) {
                if (labels == null) {
                    labels = choose("labels", transports::labels, List.of(NATS, LOCAL), "label store");
                }
            }
        }
        return labels;
    }

    /**
     * Which server does each job only one server should do. A duty is held like a label, with the duty's name as
     * label and role, so {@link LabelLeases#renew} takes it when nobody holds it.
     */
    public @NotNull LabelLeases duties() {
        if (duties == null) {
            synchronized (this) {
                if (duties == null) {
                    duties = choose("duties", transports::duties, List.of(NATS, LOCAL), "duty store");
                }
            }
        }
        return duties;
    }

    public void close() {
        if (bus != null) {
            bus.close();
        }
        if (directory != null) {
            directory.close();
        }
        nats.close();
    }

    /**
     * Takes what config named, or the first of {@code preferred} that can run here.
     *
     * @param seam      the config key under {@code core.network}
     * @param registry  where to look a name up
     * @param preferred what to try when config says to work it out, best first
     */
    private <T> @NotNull T choose(@NotNull String seam, @NotNull Lookup<T> registry, @NotNull List<String> preferred,
                                  @NotNull String describedAs) {
        final String named = core.getConfig().getOrSaveString("core.network." + seam, NetworkTransports.AUTO);

        if (!NetworkTransports.AUTO.equalsIgnoreCase(named)) {
            final Optional<T> chosen = registry.get(named);
            if (chosen.isPresent()) {
                log.info("Using the '{}' {}", named, describedAs).submit();
                return chosen.get();
            }

            log.warn("No {} named '{}' could be used, falling back", describedAs, named).submit();
        }

        for (String candidate : preferred) {
            final Optional<T> chosen = registry.get(candidate);
            if (chosen.isPresent()) {
                log.info("Using the '{}' {}", candidate, describedAs).submit();
                return chosen.get();
            }
        }

        throw new IllegalStateException("No " + describedAs + " is available, which should be impossible");
    }

    private @NotNull MessageBus startedNatsBus() {
        final NatsMessageBus natsBus = new NatsMessageBus(nats.getConnection(), nats.prefix(), NetworkLayer::serverName);
        natsBus.start();
        return natsBus;
    }

    private static @NotNull String serverName() {
        return Core.getCurrentRealm().getServer().getName();
    }

    @FunctionalInterface
    private interface Lookup<T> {
        @NotNull Optional<T> get(@NotNull String name);
    }
}
