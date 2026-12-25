package me.mykindos.betterpvp.buildserver;

import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Keeps folders by name outside this server, which starts empty every time. Calls run one after another, off the main thread. */
interface BuildStore {

    CompletableFuture<Set<String>> entries();

    /** Fills the folder with the newest version, or answers false when there is no such entry. */
    CompletableFuture<Boolean> load(String entry, Path folder);

    /** Keeps the folder as the entry's newest version. The folder must not change until this is done. */
    CompletableFuture<Void> save(String entry, Path folder);

    /** Saves beside the other calls. A large folder can take minutes, and they would wait for it. */
    CompletableFuture<Void> saveLarge(String entry, Path folder);

    /** Drops every version of an entry. */
    CompletableFuture<Void> delete(String entry);

    /** Drops the versions that newer ones make unneeded. This can take minutes, so any other call cancels it. */
    CompletableFuture<Void> trim();

    /** Has a trim end early, without an error. The next one does what is left. */
    void cancelTrim();
}
