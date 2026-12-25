package me.mykindos.betterpvp.core.utilities;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.UnsafeValues;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * A world lives in one of two places: stored under the main level's {@code dimensions} folder, or in an import folder
 * under the world container until Paper's first load brings it across. Copying, deleting, naming and listing worlds
 * work in whichever layout a world is in, and loading one in the older layout keeps the files Paper would drop.
 */
class UtilWorldFoldersTest {

    @TempDir
    Path container;

    private final List<World> loaded = new ArrayList<>();
    private MockedStatic<Bukkit> bukkit;
    private World created;

    @BeforeEach
    @SuppressWarnings("deprecation") // WorldCreator reads the main level name through UnsafeValues
    void setUp() {
        final Server server = mock(Server.class);
        when(server.getLevelDirectory()).thenReturn(container.resolve("world"));
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getServer).thenReturn(server);
        final UnsafeValues unsafe = mock(UnsafeValues.class);
        when(unsafe.getMainLevelName()).thenReturn("world");
        bukkit.when(Bukkit::getUnsafe).thenReturn(unsafe);
        bukkit.when(Bukkit::getWorldContainer).thenReturn(container.toFile());
        bukkit.when(Bukkit::getWorlds).thenReturn(loaded);
        bukkit.when(() -> Bukkit.getWorld(any(String.class))).thenAnswer(call -> loaded.stream()
                .filter(world -> world.getName().equals(call.getArgument(0))).findFirst().orElse(null));
        bukkit.when(() -> Bukkit.createWorld(any(WorldCreator.class))).thenAnswer(call -> {
            final WorldCreator creator = call.getArgument(0);
            created = world(creator.name(), UtilWorld.getStorageFolder(creator.name()));
            return created;
        });
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    void aSeedIsANumberOrTheHashOfItsText() {
        assertEquals(42L, UtilWorld.parseSeed("42"));
        assertEquals("islands".hashCode(), UtilWorld.parseSeed("islands"));
    }

    @Test
    void anUnloadedWorldIsStoredUnderItsDimensionAndALoadedOneWhereItSays() {
        assertEquals(stored("arena"), UtilWorld.getStorageFolder("arena"));

        final Path elsewhere = container.resolve("elsewhere");
        loaded.add(world("arena", elsewhere));

        assertEquals(elsewhere, UtilWorld.getStorageFolder("arena"));
    }

    @Test
    void aWorldIsInItsStorageFolderOnceThereAndInItsImportFolderUntilThen() throws IOException {
        assertEquals(new File(container.toFile(), "arena"), UtilWorld.getWorldFolder("arena"));

        Files.createDirectories(stored("arena"));

        assertEquals(stored("arena").toFile(), UtilWorld.getWorldFolder("arena"));
    }

    @Test
    void deletingAWorldRemovesBothItsFolders() throws IOException {
        file(stored("arena").resolve("level.dat"));
        file(container.resolve("arena").resolve("level.dat"));

        UtilWorld.deleteWorldFolders("arena");
        UtilWorld.deleteWorldFolders("never-made");

        assertFalse(Files.exists(stored("arena")));
        assertFalse(Files.exists(container.resolve("arena")));
    }

    @Test
    void aStoredWorldCopiesIntoStorageWithoutItsLockOrId() throws IOException {
        file(stored("template").resolve("level.dat"));
        file(stored("template").resolve("region").resolve("r.0.0.mca"));
        file(stored("template").resolve("session.lock"));
        file(stored("template").resolve("uid.dat"));

        UtilWorld.copyWorld("template", "copy");

        assertEquals(Set.of("level.dat", "region"), names(stored("copy")));
        assertTrue(Files.exists(stored("copy").resolve("region").resolve("r.0.0.mca")));
        assertFalse(Files.exists(container.resolve("copy")));
    }

    @Test
    void aWorldWaitingForImportCopiesIntoAnImportFolder() throws IOException {
        file(container.resolve("template").resolve("level.dat"));
        file(container.resolve("template").resolve("uid.dat"));

        UtilWorld.copyWorld("template", "copy");

        assertEquals(Set.of("level.dat"), names(container.resolve("copy")));
        assertFalse(Files.exists(stored("copy")));
    }

    @Test
    void aWorldWithNothingToImportIsCreatedAsItIs() {
        final World world = UtilWorld.createWorld(WorldCreator.name("fresh"));

        assertSame(created, world);
        assertFalse(Files.exists(stored("fresh")));
    }

    @Test
    void aWorldThatIsLoadedIsReturnedWithItsFilesLeftAlone() throws IOException {
        // As the default world is, with the folders of every other world beside its level.dat
        file(container.resolve("void").resolve("level.dat"));
        file(container.resolve("void").resolve("dimensions").resolve("other").resolve("level.dat"));
        final World main = world("void", stored("void"));
        loaded.add(main);

        assertSame(main, UtilWorld.createWorld(WorldCreator.name("void")));

        assertNull(created);
        assertFalse(Files.exists(stored("void")));
    }

    @Test
    void importingAWorldKeepsItsOwnFilesAndTheDataPaperDrops() throws IOException {
        final Path imported = container.resolve("island");
        file(imported.resolve("level.dat"));
        file(imported.resolve("region").resolve("r.0.0.mca"));
        file(imported.resolve("datapoints.yml"));
        file(imported.resolve("mask").resolve("terrain.png"));
        file(imported.resolve("data").resolve("raids.dat"));
        file(imported.resolve("data").resolve("map_0.dat"));
        // Already in storage, so neither is overwritten by the copy in the import folder
        Files.createDirectories(stored("island").resolve("data"));
        Files.writeString(stored("island").resolve("datapoints.yml"), "kept");
        Files.writeString(stored("island").resolve("data").resolve("map_0.dat"), "kept");

        final World world = UtilWorld.createWorld(WorldCreator.name("island"));

        assertSame(created, world);
        assertEquals(Set.of("datapoints.yml", "mask", "data"), names(stored("island")));
        assertEquals("kept", Files.readString(stored("island").resolve("datapoints.yml")));
        assertTrue(Files.exists(stored("island").resolve("mask").resolve("terrain.png")));
        assertTrue(Files.exists(stored("island").resolve("data").resolve("raids.dat")));
        assertEquals("kept", Files.readString(stored("island").resolve("data").resolve("map_0.dat")));
    }

    @Test
    void aWorldThatFailsToLoadStillHasItsSavedDataCleanedUp() throws IOException {
        file(container.resolve("broken").resolve("level.dat"));
        file(container.resolve("broken").resolve("data").resolve("raids.dat"));
        bukkit.when(() -> Bukkit.createWorld(any(WorldCreator.class))).thenReturn(null);

        assertNull(UtilWorld.createWorld(WorldCreator.name("broken")));
    }

    @Test
    void aFolderIsNamedAfterTheWorldItHolds() throws IOException {
        final NamespacedKey key = WorldCreator.name("arena").key();
        Files.createDirectories(stored("arena"));
        final Path custom = container.resolve("world").resolve("dimensions").resolve("bpvp").resolve("camps")
                .resolve("one");
        Files.createDirectories(custom);
        Files.createDirectories(container.resolve("maps").resolve("arena"));

        final String storedName = UtilWorld.getWorldName(stored("arena").toFile());

        assertEquals(key.namespace().equals(NamespacedKey.MINECRAFT) ? key.value() : key.asString(), storedName);
        assertEquals("bpvp:camps/one", UtilWorld.getWorldName(custom.toFile()));
        assertEquals("maps/arena", UtilWorld.getWorldName(container.resolve("maps").resolve("arena").toFile()));
    }

    @Test
    void theUnloadedWorldsAreEveryWorldOnDiskThatIsNotLoaded() throws IOException {
        Files.createDirectories(container.resolve("world").resolve("dimensions").resolve("bpvp").resolve("unloaded")
                .resolve("region"));
        Files.createDirectories(container.resolve("world").resolve("dimensions").resolve("bpvp").resolve("open")
                .resolve("region"));
        file(container.resolve("waiting").resolve("level.dat"));
        file(container.resolve("maps").resolve("nested").resolve("level.dat"));
        file(container.resolve("running").resolve("level.dat"));
        Files.createDirectories(container.resolve("plugins").resolve("Core"));
        file(container.resolve("server.properties"));
        loaded.add(world("bpvp:open", container.resolve("world").resolve("dimensions").resolve("bpvp")
                .resolve("open")));
        loaded.add(world("running", container.resolve("running")));

        final Set<String> unloaded = UtilWorld.getUnloadedWorlds().stream()
                .map(file -> container.relativize(file.toPath()).toString().replace(File.separatorChar, '/'))
                .collect(Collectors.toSet());

        assertEquals(Set.of("world/dimensions/bpvp/unloaded", "waiting", "maps/nested"), unloaded);
    }

    private Path stored(String name) {
        final NamespacedKey key = WorldCreator.name(name).key();
        return container.resolve("world").resolve("dimensions").resolve(key.namespace()).resolve(key.value());
    }

    private static World world(String name, Path path) {
        final World world = mock(World.class);
        when(world.getName()).thenReturn(name);
        when(world.getWorldPath()).thenReturn(path);
        when(world.getWorldFolder()).thenReturn(path.toFile());
        return world;
    }

    private static void file(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, "x");
    }

    private static Set<String> names(Path folder) {
        final File[] files = folder.toFile().listFiles();
        return files == null ? Set.of() : Arrays.stream(files).map(File::getName).collect(Collectors.toSet());
    }
}
