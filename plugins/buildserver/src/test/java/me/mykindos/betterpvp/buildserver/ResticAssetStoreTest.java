package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
             {"id":"4","time":"2026-12-01T10:00:00Z","tags":["asset=camps/barracks","type=structure"]},
             {"id":"5","time":"2026-12-01T10:00:00Z","tags":["asset=npcs","type=model"]},
             {"id":"6","time":"2026-12-01T10:00:00Z","tags":["asset=x","type=unknown"]}]
            END
              ;;
              find) echo "$*" > "$(dirname "$0")/find"
                echo '[{"matches":[{"path":"/barracks_1.structure"},{"path":"/barracks_2.structure"}],"hits":2,"snapshot":"4"}]' ;;
              restore) echo "$3" > "${@: -1}/restored" ;;
            esac
            """;

    @TempDir
    private Path folder;

    @Test
    @DisplayName("gives the versions of each world and structure, with the build it came from, and its files")
    void versions() throws IOException {
        final Path restic = Files.writeString(folder.resolve("restic"), RESTIC);
        Files.setPosixFilePermissions(restic, PosixFilePermissions.fromString("rwx------"));
        final AssetStore store = new ResticAssetStore(restic.toString(), Map.of("ASSETS_BUCKET", "bucket", "ASSETS_RESTIC_PASSWORD", "password",
                "ASSETS_AWS_ACCESS_KEY_ID", "id", "ASSETS_AWS_SECRET_ACCESS_KEY", "key"));
        assertFalse(store.isWritable());

        final AssetVersion spawn = new AssetVersion("2", "spawn", AssetVersion.WORLD, Instant.parse("2026-12-02T08:00:00Z"), "New");
        assertEquals(Set.of(spawn, new AssetVersion("1", "spawn", AssetVersion.WORLD, Instant.parse("2026-12-01T10:00:00.5Z"), null), new AssetVersion("3", "templates/camp", AssetVersion.WORLD, Instant.parse("2026-12-01T10:00:00Z"), null),
                        new AssetVersion("4", "camps/barracks", AssetVersion.STRUCTURE, Instant.parse("2026-12-01T10:00:00Z"), null),
                        new AssetVersion("5", "npcs", AssetVersion.MODEL, Instant.parse("2026-12-01T10:00:00Z"), null)),
                Set.copyOf(store.versions().join()));
        assertEquals("s3:s3.us-east-2.amazonaws.com/bucket/assets password id key", Files.readString(folder.resolve("logins")).strip());

        final List<AssetVersion> structures = store.versions().join().stream().filter(version -> version.getType().equals(AssetVersion.STRUCTURE)).toList();
        assertEquals(Map.of("4", List.of("barracks_1.structure", "barracks_2.structure")), store.files(structures, ".structure").join());
        assertEquals("--json find --no-lock --snapshot 4 *.structure", Files.readString(folder.resolve("find")).strip());
        assertEquals(Map.of(), store.files(List.of(), ".structure").join());

        store.load(spawn, folder.resolve("world")).join();
        assertEquals("2", Files.readString(folder.resolve("world/restored")).strip());
    }

    @Test
    @DisplayName("publishes with a login of its own, the way the assets tool does, and names the build")
    void publishes() throws IOException {
        final Path restic = Files.writeString(folder.resolve("restic"), """
                #!/bin/bash
                cd "$(dirname "$0")"
                echo "$RESTIC_REPOSITORY $RESTIC_PASSWORD $AWS_ACCESS_KEY_ID $AWS_SECRET_ACCESS_KEY" > logins
                echo "$*" > call
                """);
        Files.setPosixFilePermissions(restic, PosixFilePermissions.fromString("rwx------"));
        final AssetStore store = new ResticAssetStore(restic.toString(), Map.of("ASSETS_BUCKET", "bucket", "ASSETS_RESTIC_PASSWORD", "password",
                "ASSETS_AWS_ACCESS_KEY_ID", "id", "ASSETS_AWS_SECRET_ACCESS_KEY", "key",
                "ASSETS_PUBLISH_AWS_ACCESS_KEY_ID", "writer", "ASSETS_PUBLISH_AWS_SECRET_ACCESS_KEY", "pen"));
        assertTrue(store.isWritable());

        store.publish("templates/camp", AssetVersion.WORLD, folder, "Mira", "New").join();
        assertEquals("s3:s3.us-east-2.amazonaws.com/bucket/assets password writer pen", Files.readString(folder.resolve("logins")).strip());
        assertEquals("--json backup . --retry-lock 1m --host assets --tag asset=templates/camp --tag type=world --tag author=TWlyYQ "
                + "--tag msg=RnJvbSB0aGUgYnVpbGQgTmV3 --tag build=.004eew", Files.readString(folder.resolve("call")).strip());
    }

    @Test
    @DisplayName("is empty on a server without one")
    void withoutBucket() {
        assertEquals(List.of(), List.copyOf(new ResticAssetStore("restic", Map.of()).versions().join()));
    }
}
