package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("The asset store")
@DisabledOnOs(OS.WINDOWS)
class ResticAssetStoreTest {

    /** Stands in for restic, with the snapshots the assets tool makes. */
    private static final String RESTIC = """
            #!/bin/bash
            echo "$RESTIC_REPOSITORY $RESTIC_PASSWORD $AWS_ACCESS_KEY_ID $AWS_SECRET_ACCESS_KEY" > "$(dirname "$0")/logins"
            case $2 in
              snapshots) cat <<'END'
            [{"id":"1","time":"2026-12-01T10:00:00.5Z","tags":["asset=spawn","type=world","author=TWlyYQ","msg=Rmlyc3Q"]},
             {"id":"2","time":"2026-12-02T09:00:00+01:00","tags":["asset=spawn","type=world","build=.004eew"]},
             {"id":"3","time":"2026-12-01T10:00:00Z","tags":["asset=templates/camp","type=world"]},
             {"id":"4","time":"2026-12-01T10:00:00Z","tags":["asset=plugins/x","type=file"]}]
            END
              ;;
              restore) echo "$3" > "${@: -1}/restored" ;;
            esac
            """;

    @TempDir
    private Path folder;

    @Test
    @DisplayName("gives the newest version of each world, with the build it came from, and its files")
    void newest() throws IOException {
        final Path restic = Files.writeString(folder.resolve("restic"), RESTIC);
        Files.setPosixFilePermissions(restic, PosixFilePermissions.fromString("rwx------"));
        final AssetStore store = new ResticAssetStore(restic.toString(), Map.of("ASSETS_BUCKET", "bucket", "ASSETS_RESTIC_PASSWORD", "password",
                "ASSETS_AWS_ACCESS_KEY_ID", "id", "ASSETS_AWS_SECRET_ACCESS_KEY", "key"));

        final PublishedWorld spawn = new PublishedWorld("2", "spawn", Instant.parse("2026-12-02T08:00:00Z"), "New");
        assertEquals(Set.of(spawn, new PublishedWorld("3", "templates/camp", Instant.parse("2026-12-01T10:00:00Z"), null)),
                Set.copyOf(store.newest().join()));
        assertEquals("s3:s3.us-east-2.amazonaws.com/bucket/assets password id key", Files.readString(folder.resolve("logins")).strip());

        store.load(spawn, folder.resolve("world")).join();
        assertEquals("2", Files.readString(folder.resolve("world/restored")).strip());
    }

    @Test
    @DisplayName("is empty on a server without one")
    void withoutBucket() {
        assertEquals(List.of(), List.copyOf(new ResticAssetStore("restic", Map.of()).newest().join()));
    }
}
