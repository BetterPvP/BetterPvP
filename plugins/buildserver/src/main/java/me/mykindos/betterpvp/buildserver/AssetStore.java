package me.mykindos.betterpvp.buildserver;

import java.nio.file.Path;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;

/** The worlds that game servers load. A server that starts takes the newest version of each. */
interface AssetStore {

    /** Every version of every world. */
    CompletableFuture<Collection<PublishedWorld>> versions();

    /** Fills a folder with a version's files. */
    CompletableFuture<Void> load(PublishedWorld version, Path folder);

    /** Whether this server may publish. */
    boolean isWritable();

    /** Makes a folder's files the newest version of a world. The version keeps the time, who published it and the build it is from. */
    CompletableFuture<Void> publish(String world, Path folder, String author, String build);
}
