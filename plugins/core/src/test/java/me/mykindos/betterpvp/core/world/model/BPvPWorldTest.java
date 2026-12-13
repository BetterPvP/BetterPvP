package me.mykindos.betterpvp.core.world.model;

import me.mykindos.betterpvp.core.utilities.model.description.Description;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

@DisplayName("A BetterPvP world wraps a world by name, loaded or not")
class BPvPWorldTest {

    @TempDir
    Path folder;

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a loaded world is wrapped with its name")
    void wrapsALoadedWorld() {
        final World arena = server.addSimpleWorld("arena");
        final BPvPWorld wrapped = new BPvPWorld(arena);

        assertEquals("arena", wrapped.getName());
        assertSame(arena, wrapped.getWorld());
        assertTrue(wrapped.isLoaded());
    }

    @Test
    @DisplayName("a world named before it loads is picked up once it has")
    void picksUpTheWorldLater() {
        final BPvPWorld wrapped = new BPvPWorld("later");
        assertFalse(wrapped.isLoaded());
        assertNull(wrapped.getWorld());

        final World later = server.addSimpleWorld("later");
        wrapped.checkLoaded();

        assertSame(later, wrapped.getWorld());
    }

    @Test
    @DisplayName("worlds are the same by name, and sort by name ignoring case")
    void identityAndOrder() {
        assertEquals(new BPvPWorld("arena"), new BPvPWorld("arena"));
        assertEquals(new BPvPWorld("arena").hashCode(), new BPvPWorld("arena").hashCode());
        assertNotEquals(new BPvPWorld("arena"), new BPvPWorld("Arena"));
        assertNotEquals(new BPvPWorld("arena"), "arena");

        final List<BPvPWorld> worlds = new ArrayList<>(List.of(
                new BPvPWorld("world"), new BPvPWorld("Arena"), new BPvPWorld("boss")));
        Collections.sort(worlds);
        assertEquals(List.of("Arena", "boss", "world"), worlds.stream().map(BPvPWorld::getName).toList());
    }

    @Test
    @DisplayName("a folder must be a directory holding a world")
    void folderMustHoldAWorld() throws IOException {
        final File file = Files.createFile(folder.resolve("level.txt")).toFile();
        assertThrows(IllegalArgumentException.class, () -> new BPvPWorld(file));

        final File empty = Files.createDirectory(folder.resolve("empty")).toFile();
        assertThrows(IllegalArgumentException.class, () -> new BPvPWorld(empty));
    }

    @Test
    @DisplayName("an unloaded world describes only its name and that it isn't loaded")
    void describesAnUnloadedWorld() {
        final Description description = new BPvPWorld("gone").getDescription();

        assertEquals(2, description.getProperties().size());
        assertEquals("gone", plain(description.getProperties().get("Name")));
        assertEquals("false", plain(description.getProperties().get("Loaded")));
    }

    @Test
    @DisplayName("an already loaded world isn't created again")
    void createSkipsALoadedWorld() {
        final World arena = server.addSimpleWorld("arena");
        final BPvPWorld wrapped = new BPvPWorld(arena);

        wrapped.createWorld();

        assertSame(arena, wrapped.getWorld());
    }

    @Test
    @DisplayName("a loaded world also describes its environment, seed, chunks, players, rules and size on disk")
    void describesALoadedWorld() {
        final WorldMock arena = server.addSimpleWorld("arena");
        arena.setPVP(false);

        // MockBukkit has no force-loaded chunks, view distance or world folder
        final WorldMock described = spy(arena);
        doReturn(List.of()).when(described).getForceLoadedChunks();
        doReturn(7).when(described).getViewDistance();
        doReturn(folder).when(described).getWorldPath();
        final Description description = new BPvPWorld(described).getDescription();

        assertEquals("true", plain(description.getProperties().get("Loaded")));
        assertEquals("NORMAL", plain(description.getProperties().get("Environment")));
        assertEquals(String.valueOf(arena.getSeed()), plain(description.getProperties().get("Seed")));
        assertEquals("0", plain(description.getProperties().get("Players Loaded")));
        assertEquals("false", plain(description.getProperties().get("PvP")));
        assertEquals("0", plain(description.getProperties().get("Force loaded chunks")));
        assertTrue(description.getProperties().containsKey("Chunks Loaded"));
        assertTrue(description.getProperties().containsKey("Difficulty"));
        assertEquals("7", plain(description.getProperties().get("View Distance")));
        assertEquals("0 MB", plain(description.getProperties().get("Size")));
    }

    @Test
    @DisplayName("unloading a world sends its players to the first world's spawn and lets the world go")
    void unloads() {
        final WorldMock main = server.addSimpleWorld("main");
        final WorldMock arena = server.addSimpleWorld("arena");
        final PlayerMock player = server.addPlayer();
        player.teleport(arena.getSpawnLocation());
        final BPvPWorld wrapped = new BPvPWorld(arena);

        wrapped.unloadWorld();

        assertFalse(wrapped.isLoaded());
        assertSame(main, player.getWorld());
        assertNull(server.getWorld("arena"));
        wrapped.unloadWorld();
        assertFalse(wrapped.isLoaded());
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
