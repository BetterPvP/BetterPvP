package me.mykindos.betterpvp.proxy.resourcepack;

import com.fasterxml.jackson.databind.ObjectMapper;
import me.mykindos.betterpvp.network.protocol.ReleaseMessages;
import me.mykindos.betterpvp.proxy.ProxyConfig;
import me.mykindos.betterpvp.proxy.network.ProxyBus;
import org.postgresql.Driver;
import org.slf4j.Logger;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;

/**
 * Keeps the newest release of the configured channel. It reads it at start and again whenever
 * {@link ReleaseMessages#PACK} names the channel with a new marker. The watch repeats every notice, so one that was
 * missed while NATS was down still arrives. A database with no release, or no database at all, falls back to the
 * pack server's manifest.
 */
public final class PackReleaseFeed {

    private final ProxyConfig config;
    private final Logger logger;
    private final ObjectMapper mapper = new ObjectMapper();
    private final AtomicReference<PackRelease> current = new AtomicReference<>();
    private final BiConsumer<PackRelease, PackRelease> onChange;
    private final AtomicReference<String> marker = new AtomicReference<>();
    private final PackReleaseStore packServer;

    /**
     * @param packServer read when the database has no release, or there is no database
     * @param onChange called with the previous release (null on the first load) and the new one
     */
    public PackReleaseFeed(ProxyConfig config, Logger logger, PackReleaseStore packServer,
                           BiConsumer<PackRelease, PackRelease> onChange) {
        this.config = config;
        this.logger = logger;
        this.packServer = packServer;
        this.onChange = onChange;
    }

    public Optional<PackRelease> current() {
        return Optional.ofNullable(current.get());
    }

    public void start() {
        final Thread thread = new Thread(this::loadLoop, "bpvp-pack-release-load");
        thread.setDaemon(true);
        thread.start();
    }

    /** Reads the release again whenever the bus says this channel has a new one. */
    public void listen(ProxyBus bus) {
        bus.subscribe(ReleaseMessages.PACK, (topic, payload) -> {
            final String released = payload.getOrDefault(ReleaseMessages.MARKER, "");
            if (config.packChannel().equals(payload.get(ReleaseMessages.CHANNEL))
                    && !released.equals(marker.getAndSet(released))) {
                refresh();
            }
        });
    }

    /** Reads the release until it is answered once. */
    private void loadLoop() {
        while (!Thread.currentThread().isInterrupted()) {
            if (refresh()) {
                return;
            }
            try {
                Thread.sleep(5000L);
            } catch (InterruptedException interrupted) {
                return;
            }
        }
    }

    private boolean refresh() {
        try {
            if (config.packDatabaseUrl().isBlank()) {
                accept(packServer.latest(config.packChannel()));
                return true;
            }
            try (Connection connection = connect()) {
                reload(connection);
            }
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception ex) {
            logger.warn("Could not read the resource pack release of channel {}", config.packChannel(), ex);
            return false;
        }
    }

    /**
     * Opens the connection through the driver itself, since DriverManager cannot see a driver in a plugin's
     * class loader.
     */
    private Connection connect() throws SQLException {
        final Properties properties = new Properties();
        properties.setProperty("user", config.packDatabaseUser());
        properties.setProperty("password", config.packDatabasePassword());
        final Connection connection = new Driver().connect(config.packDatabaseUrl(), properties);
        if (connection == null) {
            throw new SQLException("Not a PostgreSQL JDBC url: " + config.packDatabaseUrl());
        }
        return connection;
    }

    private void reload(Connection connection) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
                "select manifest::text from resource_pack_release where channel = ? order by id desc limit 1")) {
            statement.setString(1, config.packChannel());
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    accept(Optional.of(mapper.readValue(result.getString(1), PackRelease.class)));
                    return;
                }
            }
        }
        accept(packServer.latest(config.packChannel()));
    }

    private void accept(Optional<PackRelease> latest) {
        if (latest.isEmpty()) {
            logger.warn("No resource pack release published to channel {}", config.packChannel());
            return;
        }
        final PackRelease release = latest.get();
        final PackRelease previous = current.getAndSet(release);
        if (previous == null || !previous.getVersion().equals(release.getVersion())) {
            logger.info("Resource pack release {} loaded from channel {}", release.getVersion(), config.packChannel());
            onChange.accept(previous, release);
        }
    }

}
