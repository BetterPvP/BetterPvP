package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import java.util.concurrent.CompletionException;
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
            for ((i = 1; i <= $#; i++)); do
              case ${!i} in
                --tag) next=$((i + 1)); tag=${!next} ;;
                --target) next=$((i + 1)); target=${!next} ;;
              esac
            done
            if [[ $command == init ]]; then mkdir "$repo"; exit; fi
            [[ -d $repo ]] || { echo "no repository" >&2; exit 10; }
            case $command in
              snapshots) echo "[$(ls "$repo" | sed 's/.*/{"tags":["&"]}/' | paste -sd,)]" ;;
              backup) mkdir -p "$repo/$tag" && cp -r . "$repo/$tag" ;;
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
    @DisplayName("says what restic said when it fails")
    void failure() throws IOException {
        Files.writeString(folder.resolve("restic"), "#!/bin/bash\necho 'wrong password' >&2\nexit 12\n");
        final CompletionException error = assertThrows(CompletionException.class, () -> store.entries().join());
        assertEquals("restic snapshots exited with 12: wrong password", error.getCause().getMessage());
    }
}
