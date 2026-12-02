package me.mykindos.betterpvp.proxy;

import org.tomlj.Toml;
import org.tomlj.TomlParseResult;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

public final class ProxyConfig {

    private final boolean packsEnabled;
    private final String packChannel;
    private final String packServer;
    private final String packDatabaseUrl;
    private final String packDatabaseUser;
    private final String packDatabasePassword;
    private final boolean networkEnabled;
    private final String natsUrl;
    private final String natsToken;
    private final String networkPrefix;
    private final String proxyName;
    private final int natsReplicas;
    private final int drainCountdownSeconds;
    private final String publicAddress;
    private final String motd;
    private final String maintenanceMotd;
    private final String maintenanceVersion;

    private ProxyConfig(
            boolean packsEnabled,
            String packChannel,
            String packServer,
            String packDatabaseUrl,
            String packDatabaseUser,
            String packDatabasePassword,
            boolean networkEnabled,
            String natsUrl,
            String natsToken,
            String networkPrefix,
            String proxyName,
            int natsReplicas,
            int drainCountdownSeconds,
            String publicAddress,
            String motd,
            String maintenanceMotd,
            String maintenanceVersion
    ) {
        this.packsEnabled = packsEnabled;
        this.packChannel = packChannel;
        this.packServer = packServer;
        this.packDatabaseUrl = packDatabaseUrl;
        this.packDatabaseUser = packDatabaseUser;
        this.packDatabasePassword = packDatabasePassword;
        this.networkEnabled = networkEnabled;
        this.natsUrl = natsUrl;
        this.natsToken = natsToken;
        this.networkPrefix = networkPrefix;
        this.proxyName = proxyName;
        this.natsReplicas = natsReplicas;
        this.drainCountdownSeconds = drainCountdownSeconds;
        this.publicAddress = publicAddress;
        this.motd = motd;
        this.maintenanceMotd = maintenanceMotd;
        this.maintenanceVersion = maintenanceVersion;
    }

    public static ProxyConfig load(Path dataDirectory) throws IOException {
        Files.createDirectories(dataDirectory);
        final Path path = dataDirectory.resolve("config.toml");
        if (Files.notExists(path)) {
            copyBundledConfig(path);
        }

        final TomlParseResult result = Toml.parse(path);
        if (result.hasErrors()) {
            throw new IOException("Invalid TOML in proxy config: " + result.errors());
        }

        return new ProxyConfig(
                result.getBoolean("resourcepack.enabled", () -> false),
                result.getString("resourcepack.channel", () -> "production"),
                result.getString("resourcepack.server", () -> "https://packs.brauw.dev"),
                result.getString("resourcepack.database_url", () -> "jdbc:postgresql://127.0.0.1:5432/betterpvp"),
                result.getString("resourcepack.database_user", () -> ""),
                result.getString("resourcepack.database_password", () -> ""),
                result.getBoolean("network.enabled", () -> false),
                result.getString("network.nats_url", () -> "nats://127.0.0.1:4222"),
                result.getString("network.nats_token", () -> ""),
                result.getString("network.prefix", () -> "bpvp"),
                // A pod's hostname is its name, which is unique among the proxies.
                result.getString("network.proxy_name", () -> System.getenv().getOrDefault("HOSTNAME", "proxy")),
                Math.toIntExact(result.getLong("network.replicas", () -> 1L)),
                Math.toIntExact(result.getLong("network.drain_countdown_seconds", () -> 120L)),
                result.getString("network.public_address", () -> ""),
                result.getString("server_list.motd", () -> "<gold><bold>BetterPvP</bold></gold>"),
                result.getString("server_list.maintenance_motd", () -> "<gold><bold>BetterPvP</bold></gold><newline><red>Down for maintenance"),
                result.getString("server_list.maintenance_version", () -> "Maintenance")
        );
    }

    public boolean packsEnabled() {
        return packsEnabled;
    }

    public String packChannel() {
        return packChannel;
    }

    public String packServer() {
        return packServer;
    }

    /** Blank reads the pack server only. */
    public String packDatabaseUrl() {
        return packDatabaseUrl;
    }

    public String packDatabaseUser() {
        return packDatabaseUser;
    }

    public String packDatabasePassword() {
        return packDatabasePassword;
    }

    public boolean networkEnabled() {
        return networkEnabled;
    }

    public String natsUrl() {
        return natsUrl;
    }

    public String natsToken() {
        return natsToken;
    }

    public String networkPrefix() {
        return networkPrefix;
    }

    /** Blank means the pod's hostname. */
    public String proxyName() {
        return proxyName.isBlank() ? System.getenv().getOrDefault("HOSTNAME", "proxy") : proxyName;
    }

    /** How many NATS servers keep a copy of the buckets this proxy makes. */
    public int natsReplicas() {
        return natsReplicas;
    }

    /** How long players are warned before an outdated proxy disconnects them. */
    public int drainCountdownSeconds() {
        return drainCountdownSeconds;
    }

    /**
     * Where players join the network, such as {@code betterpvp.net:25565}. An outdated proxy transfers its players
     * here instead of disconnecting them. Empty when unset, and then they are disconnected as before.
     */
    public Optional<InetSocketAddress> publicAddress() {
        return parseAddress(publicAddress);
    }

    static Optional<InetSocketAddress> parseAddress(String address) {
        if (address == null || address.isBlank()) {
            return Optional.empty();
        }
        final String trimmed = address.trim();
        final int colon = trimmed.lastIndexOf(':');
        if (colon < 0) {
            return Optional.of(InetSocketAddress.createUnresolved(trimmed, 25565));
        }
        try {
            final int port = Integer.parseInt(trimmed.substring(colon + 1));
            return Optional.of(InetSocketAddress.createUnresolved(trimmed.substring(0, colon), port));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** MiniMessage. */
    public String motd() {
        return motd;
    }

    /** MiniMessage. */
    public String maintenanceMotd() {
        return maintenanceMotd;
    }

    public String maintenanceVersion() {
        return maintenanceVersion;
    }

    private static void copyBundledConfig(Path path) throws IOException {
        try (InputStream inputStream = ProxyConfig.class.getResourceAsStream("/config.toml")) {
            if (inputStream == null) {
                throw new IOException("Missing bundled proxy config resource: /config.toml");
            }

            Files.copy(inputStream, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
