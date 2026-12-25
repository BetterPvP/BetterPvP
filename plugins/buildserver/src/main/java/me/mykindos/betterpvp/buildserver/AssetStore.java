package me.mykindos.betterpvp.buildserver;

import java.nio.file.Path;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;

/** The worlds that game servers load. A server that starts takes the newest version of each. */
interface AssetStore {

    /** The newest version of every world. */
    CompletableFuture<Collection<PublishedWorld>> newest();

    /** Fills a folder with a version's files. */
    CompletableFuture<Void> load(PublishedWorld version, Path folder);
}
