package me.mykindos.betterpvp.buildserver;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import org.jetbrains.annotations.Nullable;

/**
 * The restic repository of the {@code assets} tool. Each version is a snapshot, with tags such as {@code asset=spawn} and
 * {@code type=world}. A version that comes from a build has {@code build=} and its encoded name as well.
 */
class ResticAssetStore implements AssetStore {

    private static final String HOST = "assets";
    private static final String BUCKET = "ASSETS_BUCKET";

    private final @Nullable Restic restic;
    private final Executor queue = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("asset-store").factory());

    /** Without a bucket there is nothing in it. */
    ResticAssetStore(String program, Map<String, String> environment) {
        this.restic = environment.containsKey(BUCKET) ? new Restic(program, Map.of(
                "RESTIC_REPOSITORY", "s3:s3.%s.amazonaws.com/%s/assets".formatted(environment.getOrDefault("ASSETS_REGION", "us-east-2"), environment.get(BUCKET)),
                "RESTIC_PASSWORD", environment.get("ASSETS_RESTIC_PASSWORD"),
                "AWS_ACCESS_KEY_ID", environment.get("ASSETS_AWS_ACCESS_KEY_ID"),
                "AWS_SECRET_ACCESS_KEY", environment.get("ASSETS_AWS_SECRET_ACCESS_KEY"))) : null;
    }

    @Override
    public CompletableFuture<Collection<PublishedWorld>> newest() {
        if (restic == null) {
            return CompletableFuture.completedFuture(List.of());
        }
        return Restic.run(() -> {
            final Map<String, PublishedWorld> newest = new HashMap<>();
            for (JsonElement snapshot : restic.snapshots(HOST)) {
                final PublishedWorld version = read(snapshot.getAsJsonObject());
                if (version != null) {
                    newest.merge(version.getWorld(), version, (one, other) -> one.getTime().isAfter(other.getTime()) ? one : other);
                }
            }
            return newest.values();
        }, queue);
    }

    private static @Nullable PublishedWorld read(JsonObject snapshot) {
        final Map<String, String> tags = new HashMap<>();
        for (JsonElement tag : snapshot.getAsJsonArray("tags")) {
            final String[] parts = tag.getAsString().split("=", 2);
            tags.put(parts[0], parts[parts.length - 1]);
        }
        if (!"world".equals(tags.get("type"))) {
            return null;
        }
        final String build = tags.get("build");
        return new PublishedWorld(snapshot.get("id").getAsString(), tags.get("asset"),
                OffsetDateTime.parse(snapshot.get("time").getAsString()).toInstant(), build == null ? null : BuildNames.decode(build));
    }

    @Override
    public CompletableFuture<Void> load(PublishedWorld version, Path folder) {
        return Restic.run(() -> {
            Folders.delete(folder);
            Files.createDirectories(folder);
            restic.run(null, "restore", version.getId(), "--no-lock", "--target", folder.toString());
            return null;
        }, queue);
    }
}
