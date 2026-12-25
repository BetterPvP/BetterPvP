package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("The restic store")
@DisabledOnOs(OS.WINDOWS)
class ResticStoreTest {

    /** Stands in for restic, with a folder per tag and restic's own exit code for a repository that does not exist. */
    private static final String RESTIC = """
            #!/bin/bash
            repo=$(dirname "$0")/repo
            shift
            command=$1
            echo "$*" >> "$(dirname "$0")/calls"
            for ((i = 1; i <= $#; i++)); do
              case ${!i} in
                --tag) next=$((i + 1)); tag=${!next} ;;
                --target) next=$((i + 1)); target=${!next} ;;
              esac
            done
            if [[ $command == init ]]; then mkdir "$repo"; exit; fi
            [[ -d $repo ]] || { echo "no repository" >&2; exit 10; }
            case $command in
              snapshots) echo "[$(ls "$repo" | sed 's/.*/{"id":"&-1","tags":["&"]}/' | paste -sd,)]" ;;
              unlock) rm -f "$repo/../locked" ;;
              backup) [[ ! -e $repo/../locked ]] || { echo "locked" >&2; exit 11; }; mkdir -p "$repo/$tag" && cp -r . "$repo/$tag" ;;
              forget) [[ ! -e $repo/../locked ]] || { echo "locked" >&2; exit 11; }; for id in "$@"; do rm -rf "$repo/${id%-1}"; done ;;
              prune) [[ ! -e $repo/../slow ]] || { touch "$repo/../pruning"; exec sleep 60; } ;;
              restore) cp -r "$repo/$tag/." "$target" ;;
            esac
            """;

    @TempDir
    private Path folder;
    private ResticStore store;

    @BeforeEach
    void install() throws IOException {
        final Path restic = Files.writeString(folder.resolve("restic"), RESTIC);
        Files.setPosixFilePermissions(restic, PosixFilePermissions.fromString("rwx------"));
        store = new ResticStore(restic.toString());
    }

    @Test
    @DisplayName("makes the repository the first time, and gives back what was saved in place of what was there")
    void roundTrip() throws IOException {
        assertEquals(Set.of(), store.entries().join());
        final Path saved = Files.createDirectories(folder.resolve("saved"));
        Files.writeString(saved.resolve("region.mca"), "walls");
        store.save("build=castle", saved).join();
        assertEquals(Set.of("build=castle"), store.entries().join());

        final Path loaded = Files.createDirectories(folder.resolve("loaded"));
        Files.writeString(loaded.resolve("old.mca"), "old");
        assertTrue(store.load("build=castle", loaded).join());
        assertEquals("walls", Files.readString(loaded.resolve("region.mca")));
        assertFalse(Files.exists(loaded.resolve("old.mca")));
        assertFalse(store.load("build=tower", loaded).join());
    }

    @Test
    @DisplayName("deletes only the entry it is asked to")
    void delete() throws IOException {
        store.entries().join();
        final Path saved = Files.createDirectories(folder.resolve("saved"));
        store.save("upload=a", saved).join();
        store.saveLarge("upload=b", saved).join();
        store.delete("upload=a").join();
        assertEquals(Set.of("upload=b"), store.entries().join());
        store.delete("upload=gone").join();
        assertEquals(1, Files.readAllLines(folder.resolve("calls")).stream().filter(call -> call.startsWith("forget")).count());
    }

    @Test
    @DisplayName("trims each build on its own, after dropping a lock that a killed server left")
    void trim() throws IOException {
        store.entries().join();
        store.trim().join();
        final List<String> calls = Files.readAllLines(folder.resolve("calls"));
        assertEquals(List.of("unlock",
                "forget --host builds --group-by host,tags --keep-within 2d --keep-within-daily 30d --keep-monthly unlimited",
                "prune --max-repack-size 200M"), calls.subList(calls.size() - 3, calls.size()));
    }

    @Test
    @DisplayName("saves although a killed server left its lock behind")
    void saveClearsLock() throws IOException {
        store.entries().join();
        Files.createFile(folder.resolve("locked"));
        store.save("build=castle", Files.createDirectories(folder.resolve("saved"))).join();
        assertEquals(Set.of("build=castle"), store.entries().join());
    }

    @Test
    @DisplayName("deletes although a killed server left its lock behind")
    void deleteClearsLock() throws IOException {
        store.save("upload=a", Files.createDirectories(folder.resolve("saved"))).join();
        Files.createFile(folder.resolve("locked"));
        store.delete("upload=a").join();
        assertEquals(Set.of(), store.entries().join());
    }

    @Test
    @DisplayName("ends a trim at once when there is something to save, and only that one")
    void saveCancelsTrim() throws Exception {
        store.entries().join();
        Files.createFile(folder.resolve("slow"));
        final CompletableFuture<Void> trim = store.trim();
        while (!Files.exists(folder.resolve("pruning"))) {
            assertFalse(trim.isDone());
            Thread.sleep(10);
        }
        final Path saved = Files.createDirectories(folder.resolve("saved"));
        store.save("build=castle", saved).get(20, TimeUnit.SECONDS);
        trim.join();

        Files.delete(folder.resolve("slow"));
        store.trim().join();
        assertEquals("prune --max-repack-size 200M", Files.readAllLines(folder.resolve("calls")).getLast());
    }

    @Test
    @DisplayName("says what restic said when it fails")
    void failure() throws IOException {
        Files.writeString(folder.resolve("restic"), "#!/bin/bash\necho 'wrong password' >&2\nexit 12\n");
        final CompletionException error = assertThrows(CompletionException.class, () -> store.entries().join());
        assertEquals("restic snapshots exited with 12: wrong password", error.getCause().getMessage());
    }
}
