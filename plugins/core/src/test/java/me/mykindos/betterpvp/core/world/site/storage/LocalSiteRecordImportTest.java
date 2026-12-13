package me.mykindos.betterpvp.core.world.site.storage;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Records left on disk from before the store are imported once: each {@code <site>/<owner>.json} goes to the store,
 * anything else is ignored, and the folder is set aside only when nothing went wrong, so a failed import is tried
 * again next start.
 */
@DisplayName("Importing site records from disk")
class LocalSiteRecordImportTest {

    @TempDir
    Path folder;

    private Path root;
    private SiteStorage storage;

    @BeforeEach
    void setUp() throws IOException {
        root = folder.resolve("sites");
        Files.createDirectories(root.resolve("camp"));
        storage = mock(SiteStorage.class);
        when(storage.write(any(SiteKey.class), any(byte[].class), anyLong())).thenReturn(CompletableFuture.completedFuture(1L));
    }

    private void record(String site, String file) throws IOException {
        Files.createDirectories(root.resolve(site));
        Files.writeString(root.resolve(site).resolve(file), "{}");
    }

    @Test
    @DisplayName("imports each owner's record, skips files that aren't one, and sets the folder aside")
    void imports() throws IOException {
        record("camp", "42.json");
        record("camp", "notes.json");
        record("camp", "7.txt");
        Files.writeString(root.resolve("stray.json"), "{}");

        assertEquals(1, new LocalSiteRecordImport(root, storage).run());

        verify(storage).write(eq(SiteKey.of("camp", 42L)), any(byte[].class), eq(0L));
        assertFalse(Files.exists(root));
        assertTrue(Files.isDirectory(folder.resolve("sites.imported")));
    }

    @Test
    @DisplayName("a record the store won't take keeps the folder for another try, the others still go in")
    void failedWriteKeepsTheFolder() throws IOException {
        record("camp", "1.json");
        record("camp", "2.json");
        when(storage.write(eq(SiteKey.of("camp", 1L)), any(byte[].class), anyLong()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("database down")));

        assertEquals(1, new LocalSiteRecordImport(root, storage).run());

        assertTrue(Files.isDirectory(root));
    }

    @Test
    @DisplayName("a folder already set aside in the way leaves this one where it is, imported")
    void cantSetAside() throws IOException {
        record("camp", "3.json");
        Files.createDirectories(folder.resolve("sites.imported").resolve("old"));

        assertEquals(1, new LocalSiteRecordImport(root, storage).run());

        assertTrue(Files.isDirectory(root));
    }

    @Test
    @DisplayName("with no folder of records, the plugin's import does nothing")
    void nothingToImport() {
        final Core core = mock(Core.class);
        when(core.getDataFolder()).thenReturn(folder.resolve("plugin").toFile());

        assertEquals(0, new LocalSiteRecordImport(core, storage).run());

        verify(storage, never()).write(any(SiteKey.class), any(byte[].class), anyLong());
    }
}
