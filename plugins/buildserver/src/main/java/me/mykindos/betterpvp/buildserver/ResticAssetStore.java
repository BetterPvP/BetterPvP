package me.mykindos.betterpvp.buildserver;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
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
    private static final List<String> TYPES = List.of(AssetVersion.WORLD, AssetVersion.STRUCTURE, AssetVersion.MODEL);

    private final @Nullable Restic restic;
    private final @Nullable Restic writer;
    private final Executor queue = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("asset-store").factory());

    /** Without a bucket there is nothing in it. */
    ResticAssetStore(String program, Map<String, String> environment) {
        this.restic = login(program, environment, "ASSETS_AWS_");
        this.writer = login(program, environment, "ASSETS_PUBLISH_AWS_");
    }

    private static @Nullable Restic login(String program, Map<String, String> environment, String prefix) {
        return environment.containsKey(BUCKET) && environment.containsKey(prefix + "ACCESS_KEY_ID") ? new Restic(program, Map.of(
                "RESTIC_REPOSITORY", "s3:s3.%s.amazonaws.com/%s/assets".formatted(environment.getOrDefault("ASSETS_REGION", "us-east-2"), environment.get(BUCKET)),
                "RESTIC_PASSWORD", environment.get("ASSETS_RESTIC_PASSWORD"),
                "AWS_ACCESS_KEY_ID", environment.get(prefix + "ACCESS_KEY_ID"),
                "AWS_SECRET_ACCESS_KEY", environment.get(prefix + "SECRET_ACCESS_KEY"))) : null;
    }

    @Override
    public CompletableFuture<Collection<AssetVersion>> versions() {
        if (restic == null) {
            return CompletableFuture.completedFuture(List.of());
        }
        return Restic.run(() -> {
            final List<AssetVersion> versions = new ArrayList<>();
            for (JsonElement snapshot : restic.snapshots(HOST)) {
                final AssetVersion version = read(snapshot.getAsJsonObject());
                if (version != null) {
                    versions.add(version);
                }
            }
            return versions;
        }, queue);
    }

    private static @Nullable AssetVersion read(JsonObject snapshot) {
        final Map<String, String> tags = new HashMap<>();
        for (JsonElement tag : snapshot.getAsJsonArray("tags")) {
            final String[] parts = tag.getAsString().split("=", 2);
            tags.put(parts[0], parts[parts.length - 1]);
        }
        final String type = tags.getOrDefault("type", "");
        if (!TYPES.contains(type)) {
            return null;
        }
        final String build = tags.get("build");
        return new AssetVersion(snapshot.get("id").getAsString(), tags.get(AssetVersion.MODEL.equals(type) ? "model" : "asset"), type,
                OffsetDateTime.parse(snapshot.get("time").getAsString()).toInstant(), build == null ? null : BuildNames.decode(build));
    }

    @Override
    public CompletableFuture<Map<String, List<String>>> files(Collection<AssetVersion> versions, String end) {
        // Without a version it would look in all of them
        if (restic == null || versions.isEmpty()) {
            return CompletableFuture.completedFuture(Map.of());
        }
        return Restic.run(() -> {
            final List<String> arguments = new ArrayList<>(List.of("find", "--no-lock"));
            versions.forEach(version -> arguments.addAll(List.of("--snapshot", version.getId())));
            arguments.add("*" + end);
            final Map<String, List<String>> files = new HashMap<>();
            for (JsonElement found : JsonParser.parseString(restic.run(null, arguments.toArray(String[]::new))).getAsJsonArray()) {
                files.put(found.getAsJsonObject().get("snapshot").getAsString(), found.getAsJsonObject().getAsJsonArray("matches").asList().stream()
                        .map(match -> Path.of(match.getAsJsonObject().get("path").getAsString()).getFileName().toString()).toList());
            }
            return files;
        }, queue);
    }

    @Override
    public CompletableFuture<Void> load(AssetVersion version, Path folder) {
        return Restic.run(() -> {
            Folders.delete(folder);
            Files.createDirectories(folder);
            restic.run(null, "restore", version.getId(), "--no-lock", "--target", folder.toString());
            return null;
        }, queue);
    }

    @Override
    public boolean isWritable() {
        return restic != null && writer != null;
    }

    @Override
    public CompletableFuture<Void> publish(String asset, String type, Path folder, String author, String build) {
        return Restic.run(() -> {
            writer.run(folder, "backup", ".", "--retry-lock", "1m", "--host", HOST, "--tag", "asset=" + asset, "--tag", "type=" + type,
                    "--tag", "author=" + encode(author), "--tag", "msg=" + encode("From the build " + build), "--tag", "build=" + BuildNames.encode(build));
            return null;
        }, queue);
    }

    /** The way the assets tool writes text in a tag, which can't hold commas. */
    private static String encode(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
