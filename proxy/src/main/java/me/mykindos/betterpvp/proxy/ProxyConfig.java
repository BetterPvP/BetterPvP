package me.mykindos.betterpvp.proxy;

import org.tomlj.Toml;
import org.tomlj.TomlParseResult;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class ProxyConfig {

    private final String orchestrationBaseUrl;
    private final long orchestrationRequestTimeoutMs;
    private final boolean packsEnabled;
    private final String packChannel;
    private final String packDatabaseUrl;
    private final String packDatabaseUser;
    private final String packDatabasePassword;
    private final boolean networkEnabled;
    private final String natsUrl;
    private final String natsToken;
    private final String networkPrefix;
    private final String proxyName;
    private final String hubSite;
    private final int natsReplicas;
    private final String motd;
    private final String maintenanceMotd;
    private final String maintenanceVersion;
    private final String icon;

    private ProxyConfig(
            String orchestrationBaseUrl,
            long orchestrationRequestTimeoutMs,
            boolean packsEnabled,
            String packChannel,
            String packDatabaseUrl,
            String packDatabaseUser,
            String packDatabasePassword,
            boolean networkEnabled,
            String natsUrl,
            String natsToken,
            String networkPrefix,
            String proxyName,
            String hubSite,
            int natsReplicas,
            String motd,
            String maintenanceMotd,
            String maintenanceVersion,
            String icon
    ) {
        this.orchestrationBaseUrl = orchestrationBaseUrl;
        this.orchestrationRequestTimeoutMs = orchestrationRequestTimeoutMs;
        this.packsEnabled = packsEnabled;
        this.packChannel = packChannel;
        this.packDatabaseUrl = packDatabaseUrl;
        this.packDatabaseUser = packDatabaseUser;
        this.packDatabasePassword = packDatabasePassword;
        this.networkEnabled = networkEnabled;
        this.natsUrl = natsUrl;
        this.natsToken = natsToken;
        this.networkPrefix = networkPrefix;
        this.proxyName = proxyName;
        this.hubSite = hubSite;
        this.natsReplicas = natsReplicas;
        this.motd = motd;
        this.maintenanceMotd = maintenanceMotd;
        this.maintenanceVersion = maintenanceVersion;
        this.icon = icon;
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
                result.getString("orchestration_base_url", () -> "http://127.0.0.1:8085/"),
                result.getLong("orchestration_request_timeout_ms", () -> 3000L),
                result.getBoolean("resourcepack.enabled", () -> false),
                result.getString("resourcepack.channel", () -> "production"),
                result.getString("resourcepack.database_url", () -> "jdbc:postgresql://127.0.0.1:5432/betterpvp"),
                result.getString("resourcepack.database_user", () -> ""),
                result.getString("resourcepack.database_password", () -> ""),
                result.getBoolean("network.enabled", () -> false),
                result.getString("network.nats_url", () -> "nats://127.0.0.1:4222"),
                result.getString("network.nats_token", () -> ""),
                result.getString("network.prefix", () -> "bpvp"),
                // A pod's hostname is its name, which is unique among the proxies.
                result.getString("network.proxy_name", () -> System.getenv().getOrDefault("HOSTNAME", "proxy")),
                result.getString("network.hub_site", () -> "hub"),
                Math.toIntExact(result.getLong("network.replicas", () -> 1L)),
                result.getString("server_list.motd", () -> "<gold><bold>BetterPvP</bold></gold>"),
                result.getString("server_list.maintenance_motd", () -> "<gold><bold>BetterPvP</bold></gold><newline><red>Down for maintenance"),
                result.getString("server_list.maintenance_version", () -> "Maintenance"),
                result.getString("server_list.icon", () -> "server-icon.png")
        );
    }

    public String orchestrationBaseUrl() {
        return orchestrationBaseUrl;
    }

    public long orchestrationRequestTimeoutMs() {
        return orchestrationRequestTimeoutMs;
    }

    public boolean packsEnabled() {
        return packsEnabled;
    }

    public String packChannel() {
        return packChannel;
    }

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

    public String hubSite() {
        return hubSite;
    }

    /** How many NATS servers keep a copy of the buckets this proxy makes. */
    public int natsReplicas() {
        return natsReplicas;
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

    /** A 64x64 PNG, relative to the plugin's folder. */
    public String icon() {
        return icon;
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
