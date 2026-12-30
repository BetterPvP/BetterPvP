package me.mykindos.betterpvp.core.world.site;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.core.world.generator.PlatformWorldGenerator;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.UnsafeValues;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Site worlds are opened, rebuilt and deleted on disk")
class SiteWorldsDiskTest {

    @TempDir
    Path server;

    private Path container;

    private final SlimeWorlds slime = mock(SlimeWorlds.class);
    private final PluginManager pluginManager = mock(PluginManager.class);
    private final List<String> created = new ArrayList<>();
    private final Location spawn = mock(Location.class);
    private SiteWorlds worlds;
    private MockedStatic<Bukkit> bukkit;
    private final Map<String, Set<String>> copiedAtCreate = new HashMap<>();

    @BeforeEach
    @SuppressWarnings("deprecation") // WorldCreator reads the main level name through UnsafeValues
    void setUp() {
        container = server.resolve("worlds");
        final Server running = mock(Server.class);
        when(running.getLevelDirectory()).thenReturn(container.resolve("world"));
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getServer).thenReturn(running);
        final UnsafeValues unsafe = mock(UnsafeValues.class);
        when(unsafe.getMainLevelName()).thenReturn("world");
        bukkit.when(Bukkit::getUnsafe).thenReturn(unsafe);
        bukkit.when(Bukkit::getWorldContainer).thenReturn(container.toFile());
        bukkit.when(Bukkit::getPluginsFolder).thenReturn(server.resolve("plugins").toFile());
        bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);
        final World fallback = mock(World.class);
        when(fallback.getSpawnLocation()).thenReturn(spawn);
        bukkit.when(Bukkit::getWorlds).thenReturn(List.of(fallback));
        bukkit.when(() -> Bukkit.createWorld(any(WorldCreator.class))).thenAnswer(call -> {
            // A world that loads would set a game rule, which needs a real server's registries, so every creation here
            // fails after noting what was on disk for it.
            final WorldCreator creator = call.getArgument(0);
            created.add(creator.name());
            final File[] files = container.resolve(creator.name()).toFile().listFiles();
            copiedAtCreate.put(creator.name(), files == null ? Set.of()
                    : Arrays.stream(files).map(File::getName).collect(Collectors.toSet()));
            return null;
        });
        // A core that isn't enabled runs its tasks straight away.
        worlds = new SiteWorlds(mock(Core.class), slime);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("a world already loaded is handed back as it is")
    void aLoadedWorldIsHandedBack() {
        final World loaded = mock(World.class);
        bukkit.when(() -> Bukkit.getWorld("sites/camp/1")).thenReturn(loaded);

        assertSame(loaded, worlds.open(WorldSource.clone("templates/camp"), "sites/camp/1").join());
        assertTrue(created.isEmpty());
    }

    @Test
    @DisplayName("a clone copies its template without the lock and id files, and is discarded when it fails to load")
    void aCloneCopiesItsTemplateAndIsDiscardedOnFailure() throws IOException {
        folder(server.resolve("templates/camp"));

        assertThrows(CompletionException.class,
                () -> worlds.open(WorldSource.clone("templates/camp"), "sites/camp/abcd").join());

        assertEquals(List.of("sites/camp/abcd"), created);
        assertEquals(Set.of("level.dat", "region"), copiedAtCreate.get("sites/camp/abcd"));
        assertFalse(Files.exists(container.resolve("sites/camp/abcd")));
    }

    @Test
    @DisplayName("a clone of a missing template, or an adopted world that isn't there, fails")
    void missingSourcesFail() {
        assertThrows(CompletionException.class,
                () -> worlds.open(WorldSource.clone("templates/gone"), "sites/gone/1").join());
        assertThrows(CompletionException.class, () -> worlds.open(WorldSource.adopt("hub"), "hub").join());
        assertTrue(created.isEmpty());
    }

    @Test
    @DisplayName("an adopted world on disk is loaded as it stands, and kept when it fails to load")
    void anAdoptedWorldLoadsAsItIs() throws IOException {
        template("hub");

        assertThrows(CompletionException.class, () -> worlds.open(WorldSource.adopt("hub"), "hub").join());

        assertEquals(List.of("hub"), created);
        assertEquals(Set.of("level.dat", "region", "session.lock", "uid.dat"), copiedAtCreate.get("hub"));
        assertTrue(Files.exists(container.resolve("hub/level.dat")));
    }

    @Test
    @DisplayName("an empty site makes its world, and gives it the same generator once it is on disk")
    void anEmptySiteMakesItsWorld() throws IOException {
        assertThrows(CompletionException.class, () -> worlds.open(WorldSource.empty("veloran"), "veloran").join());
        template("veloran");
        assertThrows(CompletionException.class, () -> worlds.open(WorldSource.empty("veloran"), "veloran").join());

        final ArgumentCaptor<WorldCreator> creators = ArgumentCaptor.forClass(WorldCreator.class);
        bukkit.verify(() -> Bukkit.createWorld(creators.capture()), times(2));
        creators.getAllValues().forEach(creator -> assertInstanceOf(PlatformWorldGenerator.class, creator.generator()));
        assertTrue(Files.exists(container.resolve("veloran/level.dat")));
    }

    @Test
    @DisplayName("an owned site with nothing to build from generates a fresh world")
    void anOwnedSiteWithoutATemplateGenerates() {
        assertThrows(CompletionException.class,
                () -> worlds.open(WorldSource.own("islands/"), "islands/owner").join());

        assertEquals(List.of("islands/owner"), created);
        assertEquals(Set.of(), copiedAtCreate.get("islands/owner"));
    }

    @Test
    @DisplayName("an owned world built from another template is rebuilt, but kept when unchosen or unchanged")
    void anOwnedWorldIsRebuiltOnlyForAChangedChoice() throws IOException {
        folder(server.resolve("templates/b"));
        Files.writeString(server.resolve("templates/b/marker-b"), "b");
        template("islands/owner");
        Files.writeString(container.resolve("islands/owner/.site-template"), "templates/a");
        final WorldSource source = WorldSource.own("islands/", "templates/a");

        assertThrows(CompletionException.class, () -> worlds.open(source, "islands/owner", null).join());
        assertThrows(CompletionException.class, () -> worlds.open(source, "islands/owner", "templates/a").join());
        verify(pluginManager, never()).callEvent(any(SiteWorldReleasedEvent.class));
        assertTrue(Files.exists(container.resolve("islands/owner/.site-template")));

        assertThrows(CompletionException.class, () -> worlds.open(source, "islands/owner", "templates/b").join());
        verify(pluginManager).callEvent(any(SiteWorldReleasedEvent.class));
        assertTrue(copiedAtCreate.get("islands/owner").contains("marker-b"));
        assertEquals(3, created.size());
    }

    @Test
    @DisplayName("a slime site with a buildable template is built in memory")
    void aSlimeSiteIsBuiltInMemory() {
        final World built = mock(World.class);
        when(slime.canBuild("templates/camp")).thenReturn(true);
        when(slime.open("templates/camp", "camps/owner")).thenReturn(CompletableFuture.completedFuture(built));

        assertSame(built, worlds.open(WorldSource.slime("camps/", "templates/camp"), "camps/owner").join());
        assertTrue(created.isEmpty());
    }

    @Test
    @DisplayName("destroying announces the world and deletes it, unless it refuses to unload")
    void destroyingDeletesUnlessItRefusesToUnload() throws IOException {
        template("sites/camp/old");
        worlds.destroy("sites/camp/old").join();
        assertFalse(Files.exists(container.resolve("sites/camp/old")));
        final ArgumentCaptor<SiteWorldReleasedEvent> released = ArgumentCaptor.forClass(SiteWorldReleasedEvent.class);
        verify(pluginManager).callEvent(released.capture());
        assertEquals("sites/camp/old", released.getValue().getWorld());

        template("sites/camp/busy");
        final World busy = loaded("sites/camp/busy");
        bukkit.when(() -> Bukkit.unloadWorld(busy, false)).thenReturn(false);
        assertThrows(CompletionException.class, () -> worlds.destroy("sites/camp/busy").join());
        assertTrue(Files.exists(container.resolve("sites/camp/busy")));
    }

    @Test
    @DisplayName("destroying a loaded world sends its players away first")
    void destroyingEvacuates() throws IOException {
        template("sites/camp/full");
        final World full = loaded("sites/camp/full");
        final Player player = mock(Player.class);
        when(full.getPlayers()).thenReturn(List.of(player));
        bukkit.when(() -> Bukkit.unloadWorld(full, false)).thenReturn(true);

        worlds.destroy("sites/camp/full").join();

        verify(player).teleport(spawn);
        assertFalse(Files.exists(container.resolve("sites/camp/full")));
    }

    @Test
    @DisplayName("unloading saves and keeps the folder, and fails if the world won't go")
    void unloadingKeepsTheFolder() throws IOException {
        worlds.unload("never-loaded").join();

        template("sites/camp/kept");
        final World kept = loaded("sites/camp/kept");
        bukkit.when(() -> Bukkit.unloadWorld(kept, true)).thenReturn(true);
        worlds.unload("sites/camp/kept").join();
        assertTrue(Files.exists(container.resolve("sites/camp/kept")));

        bukkit.when(() -> Bukkit.unloadWorld(kept, true)).thenReturn(false);
        assertThrows(CompletionException.class, () -> worlds.unload("sites/camp/kept").join());
        bukkit.verify(() -> Bukkit.unloadWorld(eq(kept), anyBoolean()), times(2));
    }

    @Test
    @DisplayName("discarding and listing work on cloned worlds nothing tracks")
    void discardingAndListing() throws IOException {
        template("sites/camp/one");
        template("sites/camp/two");
        template("sites/mine/three");

        assertEquals(Set.of("sites/camp/one", "sites/camp/two", "sites/mine/three"),
                Set.copyOf(worlds.clonedWorldsOnDisk().join()));

        worlds.discard("sites/camp/two").join();
        assertEquals(Set.of("sites/camp/one", "sites/mine/three"), Set.copyOf(worlds.clonedWorldsOnDisk().join()));
        verify(slime, never()).close(any());
    }

    @Test
    @DisplayName("a template is not a world: it is never listed, and a copy left in the world container is not used")
    void aTemplateIsNotAWorld() throws IOException {
        folder(server.resolve("templates/camp"));
        assertEquals(List.of(), List.copyOf(UtilWorld.getUnloadedWorlds()));

        template("templates/island");
        assertThrows(CompletionException.class,
                () -> worlds.open(WorldSource.clone("templates/island"), "sites/island/1").join());
        assertTrue(created.isEmpty());
    }

    private World loaded(String name) {
        final World world = mock(World.class);
        when(world.getWorldPath()).thenReturn(container.resolve(name));
        bukkit.when(() -> Bukkit.getWorld(name)).thenReturn(world);
        return world;
    }

    private void template(String folder) throws IOException {
        folder(container.resolve(folder));
    }

    private static void folder(Path root) throws IOException {
        Files.createDirectories(root.resolve("region"));
        Files.writeString(root.resolve("level.dat"), "level");
        Files.writeString(root.resolve("session.lock"), "lock");
        Files.writeString(root.resolve("uid.dat"), "uid");
    }
}
