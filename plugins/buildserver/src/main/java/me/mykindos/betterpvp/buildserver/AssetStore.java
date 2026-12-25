package me.mykindos.betterpvp.buildserver;

import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** The worlds and structures that game servers load. A server that starts takes the newest version of each. */
interface AssetStore {

    /** Every version of every asset. */
    CompletableFuture<Collection<AssetVersion>> versions();

    /** The names of the files in some versions that end a certain way, by the id of the version. */
    CompletableFuture<Map<String, List<String>>> files(Collection<AssetVersion> versions, String end);

    /** Fills a folder with a version's files. */
    CompletableFuture<Void> load(AssetVersion version, Path folder);

    /** Whether this server may publish. */
    boolean isWritable();

    /** Makes a folder's files the newest version of an asset. The version keeps the time, who published it and the build it is from. */
    CompletableFuture<Void> publish(String asset, String type, Path folder, String author, String build);
}
