package me.mykindos.betterpvp.buildmod;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import lombok.Getter;
import lombok.Value;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Knows whether the mod works with the server and whether there is a newer one, and downloads that. Everything except the
 * downloads themselves happens on the game's own thread.
 */
final class ModUpdates {

    private static final Logger LOGGER = LoggerFactory.getLogger("betterpvp-build");
    private static final URI RELEASE = URI.create("https://github.com/BetterPvP/BetterPvP/releases/download/build-mod/");
    /** The public half of the key that the Build mod workflow signs with. */
    private static final String KEY = "MCowBQYDK2VwAyEAixhCLNwLapSl8+uaSv7xqdaXRgOeXQ2R+771bYsjx4o=";
    private static final Duration PATIENCE = Duration.ofMinutes(1);
    private static final Duration BETWEEN_CHECKS = Duration.ofMinutes(10);
    private static final String AUTO = "auto-update";
    /** The jar that an update took the place of. Windows keeps it locked until the game has closed. */
    private static final String REPLACED = "replaced";

    private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(PATIENCE).build();
    private final URI release;
    private final PublicKey key;
    /** The number of the workflow's run. 0 for one that was built anywhere else, which is never updated. */
    private final int build;
    /** Null when the launcher keeps it somewhere else than in a folder of mods. */
    private final @Nullable Path jar;
    private final Path file;
    private final Executor game;
    private final Properties settings = new Properties();
    private @Nullable ModRelease newest;
    private @Nullable Long checked;
    @Getter
    private State state = State.IDLE;
    /** What the server that the player is on said. Null until it did. */
    private @Nullable Buttons server;

    enum State {
        IDLE, LOADING, FAILED,
        /** The new one is there, and the game has to start again. */
        READY
    }

    static ModUpdates create() {
        final ModContainer mod = FabricLoader.getInstance().getModContainer("betterpvp-build").orElseThrow();
        final String version = mod.getMetadata().getVersion().getFriendlyString();
        final Path jar = mod.getOrigin().getKind() == ModOrigin.Kind.PATH ? mod.getOrigin().getPaths().getFirst() : null;
        try {
            return new ModUpdates(RELEASE, KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(KEY))),
                    Integer.parseInt(version.substring(version.lastIndexOf('.') + 1)), jar == null || !Files.isRegularFile(jar) ? null : jar,
                    FabricLoader.getInstance().getConfigDir().resolve("betterpvp-build.properties"), Minecraft.getInstance());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    ModUpdates(URI release, PublicKey key, int build, @Nullable Path jar, Path file, Executor game) {
        this.release = release;
        this.key = key;
        this.build = build;
        this.jar = jar;
        this.file = file;
        this.game = game;
        if (Files.exists(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                settings.load(in);
                forgetReplaced();
            } catch (IOException e) {
                LOGGER.error("Could not read {}", file, e);
            }
        }
    }

    private void forgetReplaced() throws IOException {
        final String replaced = settings.getProperty(REPLACED);
        // The game can have started with the old one again
        if (replaced != null && jar != null && !Path.of(replaced).equals(jar)) {
            Files.deleteIfExists(Path.of(replaced));
            settings.remove(REPLACED);
            save();
        }
    }

    private void save() {
        try (OutputStream out = Files.newOutputStream(file)) {
            settings.store(out, null);
        } catch (IOException e) {
            LOGGER.error("Could not write {}", file, e);
        }
    }

    boolean isAuto() {
        return Boolean.parseBoolean(settings.getProperty(AUTO));
    }

    void switchAuto() {
        settings.setProperty(AUTO, String.valueOf(!isAuto()));
        save();
        updateAlone();
    }

    /** Whether it can update itself at all. */
    boolean isSupported() {
        return build > 0 && jar != null;
    }

    /** One of our servers answered. */
    void greet(Buttons sent) {
        server = sent;
        final long now = System.nanoTime();
        if (isSupported() && (checked == null || now - checked > BETWEEN_CHECKS.toNanos())) {
            checked = now;
            find().whenCompleteAsync((found, error) -> {
                if (error != null) {
                    LOGGER.warn("Could not look for a newer build mod", error);
                    return;
                }
                newest = found;
                if (state == State.FAILED) {
                    state = State.IDLE;
                }
                updateAlone();
            }, game);
        }
        updateAlone();
    }

    void leave() {
        server = null;
    }

    private void updateAlone() {
        if (isAuto() && state == State.IDLE && isOutdated() && newest.canStart()) {
            update();
        }
    }

    boolean isTooOld() {
        return server != null && server.getOldest() > Hello.PROTOCOL;
    }

    private boolean isTooNew() {
        return server != null && server.getProtocol() < Hello.PROTOCOL;
    }

    /** Whether the mod and the server would misunderstand each other. */
    boolean isOff() {
        return isTooOld() || isTooNew();
    }

    /** Whether there is a newer one that works with this server. The servers can be behind the newest. */
    private boolean isOutdated() {
        return server != null && newest != null && isNewer(newest, server);
    }

    private boolean isNewer(ModRelease found, Buttons server) {
        return found.getBuild() > build && found.getProtocol() <= server.getProtocol();
    }

    /** Whether a builder can start it. By itself it only tries once in a while, so they can after it failed. */
    boolean canUpdate() {
        return isOutdated() && newest.canStart() && (state == State.IDLE && !isAuto() || state == State.FAILED);
    }

    /** Whether the only way left is to download it by hand. */
    boolean isStuck() {
        return isTooOld() && (state == State.IDLE && !canUpdate() || state == State.FAILED);
    }

    private CompletableFuture<ModRelease> find() {
        return load("betterpvp-build.signed").thenApply(bytes -> {
            try {
                return ModRelease.read(bytes, key);
            } catch (GeneralSecurityException e) {
                throw new CompletionException(e);
            }
        });
    }

    void update() {
        state = State.LOADING;
        final Buttons joined = server;
        // There can be a newer one since it was last looked for, and the jar is always that of the newest
        find().thenCombine(load("betterpvp-build.jar"), (wanted, bytes) -> {
            if (!isNewer(wanted, joined) || !wanted.canStart()) {
                throw new IllegalStateException("Build " + wanted.getBuild() + " doesn't work with this game or this server");
            }
            try {
                wanted.check(bytes);
                // The loader takes the newest of two, so the old one can stay until the next start
                final Path target = jar.resolveSibling("betterpvp-build-" + wanted.getBuild() + ".jar");
                final Path part = target.resolveSibling(target.getFileName() + ".part");
                Files.write(part, bytes);
                Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
                return wanted;
            } catch (GeneralSecurityException e) {
                throw new CompletionException(e);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).whenCompleteAsync((installed, error) -> {
            if (error != null) {
                LOGGER.error("Could not update the build mod", error);
                state = State.FAILED;
                return;
            }
            state = State.READY;
            settings.setProperty(REPLACED, jar.toString());
            save();
        }, game);
    }

    private CompletableFuture<byte[]> load(String name) {
        final HttpRequest request = HttpRequest.newBuilder(release.resolve(name)).timeout(PATIENCE).build();
        return http.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray()).thenApply(response -> {
            if (response.statusCode() != 200) {
                throw new CompletionException(new IOException(name + " answered with " + response.statusCode()));
            }
            return response.body();
        });
    }

    /** What the player has to know. */
    Optional<Notice> notice() {
        if (state == State.READY) {
            return Optional.of(notice("restart", "restart.why", PanelScreen.RED));
        }
        if (isTooNew()) {
            return Optional.of(notice("too-new", "too-new.why", PanelScreen.ORANGE));
        }
        if (!isTooOld() && !isOutdated()) {
            return Optional.empty();
        }
        final String why = switch (state) {
            case LOADING -> "loading";
            case FAILED -> "failed";
            default -> newest != null && !newest.canStart() ? "needs" : isStuck() ? "by-hand" : "how";
        };
        return Optional.of(notice(isTooOld() ? "too-old" : "outdated", why, PanelScreen.ORANGE));
    }

    private static Notice notice(String title, String why, int color) {
        return new Notice(Component.translatable("betterpvp-build.update." + title), Component.translatable("betterpvp-build.update." + why), color);
    }

    @Value
    static class Notice {

        Component title;
        Component why;
        int color;
    }
}
