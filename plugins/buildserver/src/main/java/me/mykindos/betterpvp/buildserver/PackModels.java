package me.mykindos.betterpvp.buildserver;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.StreamSupport;
import java.util.zip.ZipFile;

/** The models in the resource pack that players get. The pack server lists the packs, and the one for models has a list of them. */
@Singleton
class PackModels {

    private static final Duration FRESH = Duration.ofMinutes(1);
    private static final Duration LONGEST_WAIT = Duration.ofSeconds(20);
    private static final Duration LONGEST_DOWNLOAD = Duration.ofMinutes(1);
    private static final String LIST = "assets/golem/models.json";

    private final BuildServerPlugin plugin;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(LONGEST_WAIT).followRedirects(HttpClient.Redirect.NORMAL).build();
    private CompletableFuture<Optional<Set<String>>> reading = CompletableFuture.completedFuture(Optional.empty());
    private Instant started = Instant.MIN;
    /** The address of the pack the names are from. A pack that changes gets another one. */
    private volatile String pack = "";
    private volatile Set<String> names = Set.of();

    @Inject
    PackModels(BuildServerPlugin plugin) {
        this.plugin = plugin;
    }

    /** Empty when the pack server can't be read, since builds can be published without it. */
    synchronized CompletableFuture<Optional<Set<String>>> read() {
        final String manifest = plugin.getConfig().getString("pack-manifest", "");
        if (!manifest.isEmpty() && reading.isDone() && started.isBefore(Instant.now().minus(FRESH))) {
            started = Instant.now();
            reading = get(manifest, HttpResponse.BodyHandlers.ofString())
                    .thenCompose(packs -> readPack(addressIn(packs)))
                    // The one of a request ends once the answer begins
                    .orTimeout(LONGEST_DOWNLOAD.toSeconds(), TimeUnit.SECONDS)
                    .handle((found, error) -> {
                        if (error != null) {
                            plugin.getSLF4JLogger().warn("Could not read which models the resource pack has", error);
                        }
                        return Optional.ofNullable(found);
                    });
        }
        return reading;
    }

    private static String addressIn(String manifest) {
        return StreamSupport.stream(JsonParser.parseString(manifest).getAsJsonObject().getAsJsonArray("packs").spliterator(), false)
                .map(JsonElement::getAsJsonObject).filter(found -> found.get("name").getAsString().equals("models"))
                .map(found -> found.get("url").getAsString()).findAny().orElseThrow();
    }

    private CompletableFuture<Set<String>> readPack(String address) {
        if (address.equals(pack)) {
            return CompletableFuture.completedFuture(names);
        }
        final Path file = plugin.getDataPath().resolve("models-pack.zip");
        return get(address, HttpResponse.BodyHandlers.ofFile(file)).thenApply(done -> {
            try (ZipFile zip = new ZipFile(file.toFile())) {
                names = Set.copyOf(JsonParser.parseString(new String(zip.getInputStream(zip.getEntry(LIST)).readAllBytes(), StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("models").keySet());
                pack = address;
                return names;
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }).whenComplete((found, error) -> file.toFile().delete());
    }

    private <T> CompletableFuture<T> get(String address, HttpResponse.BodyHandler<T> body) {
        return http.sendAsync(HttpRequest.newBuilder(URI.create(address)).timeout(LONGEST_WAIT).build(), body).thenApply(response -> {
            if (response.statusCode() != 200) {
                throw new CompletionException(new IOException(address + " answered " + response.statusCode()));
            }
            return response.body();
        });
    }
}
