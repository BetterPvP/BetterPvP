package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import dev.brauw.golem.api.Forma;
import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.entity.TeleportFlag;
import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.BuildPicture;
import me.mykindos.betterpvp.buildmod.protocol.CreateBuild;
import me.mykindos.betterpvp.buildmod.protocol.EnterBuild;
import me.mykindos.betterpvp.buildmod.protocol.FindBuilds;
import me.mykindos.betterpvp.buildmod.protocol.FindPicture;
import me.mykindos.betterpvp.buildmod.protocol.OpenScreen;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import me.mykindos.betterpvp.structure.SchematicFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

@DisplayName("Builds")
class BuildsTest {

    private static final int MINUTE = 60 * 20;
    /** In every list, since there is always a build for a set of structures. */
    private static final BuildPage.Build CAMP_STRUCTURES = new BuildPage.Build("Camp structures", List.of(), false, true, 0);

    @TempDir
    private Path storeFolder;
    @TempDir
    private Path machines;
    @TempDir
    private Path assetFolder;
    private FolderStore store;
    private FolderAssets assets;
    private int machine;
    private ServerMock server;
    private BuildServerPlugin plugin;

    @BeforeEach
    void boot() {
        store = new FolderStore(storeFolder);
        assets = new FolderAssets(assetFolder);
        start();
    }

    @AfterEach
    void stop() {
        store.hold.complete(null);
        MockBukkit.unmock();
    }

    /** A server on a machine that has nothing on its disk yet. */
    private void start() {
        final Path disk = machines.resolve("machine-" + machine++);
        server = MockBukkit.mock(new ServerMock() {
            @Override
            public World createWorld(WorldCreator creator) {
                final WorldMock world = new SavedWorld(creator, disk.resolve("dimensions").resolve(creator.key().getNamespace()).resolve(creator.key().getKey()));
                addWorld(world);
                return world;
            }
        });
        plugin = StoredPlugin.load(store, assets);
        settle();
    }

    private void restart() {
        server.getPluginManager().disablePlugin(plugin);
        MockBukkit.unmock();
        start();
    }

    private void settle() {
        server.getScheduler().performTicks(10);
    }

    private PlayerMock join(String name) {
        return join(name, new ArrayList<>());
    }

    /** @param sent gets what the server tells the player's mod */
    private PlayerMock join(String name, List<Object> sent) {
        final PlayerMock player = new PlayerMock(server, name, UUID.nameUUIDFromBytes(name.getBytes())) {
            @Override
            public void kick(Component reason, PlayerKickEvent.Cause cause) {
                // Stays, so the test can look at where they were
            }

            @Override
            public void sendPluginMessage(Plugin source, String channel, byte[] message) {
                sent.add(BuildModCodec.decode(message).orElseThrow());
            }

            /** MockBukkit has none. */
            @Override
            public CompletableFuture<Boolean> teleportAsync(Location location, PlayerTeleportEvent.TeleportCause cause, TeleportFlag... flags) {
                return CompletableFuture.completedFuture(teleport(location, cause));
            }
        };
        player.addAttachment(plugin, Builders.PERMISSION, true);
        server.addPlayer(player);
        settle();
        return player;
    }

    private void builds(PlayerMock player, String arguments) {
        assertTrue(server.dispatchCommand(player, "builds " + arguments));
        settle();
    }

    private static Path file(World world) {
        return world.getWorldPath().resolve("region.mca");
    }

    private static String lastMessage(PlayerMock player) {
        String key = null;
        for (Component message = player.nextComponentMessage(); message != null; message = player.nextComponentMessage()) {
            key = ((TranslatableComponent) message).key();
        }
        return key;
    }

    private Object ask(PlayerMock player, List<Object> sent, Object message) {
        sent.clear();
        server.getMessenger().dispatchIncomingMessage(player, BuildModCodec.CHANNEL, BuildModCodec.encode(message));
        settle();
        return sent.isEmpty() ? null : sent.getFirst();
    }

    @Test
    @DisplayName("the mod lists the builds with who is in them, a page at a time, and opens the one that was picked")
    void answersTheModsList() {
        final List<Object> sent = new ArrayList<>();
        final PlayerMock mira = join("Mira", sent);
        builds(mira, "new castle");
        for (int index = 10; index < 70; index++) {
            builds(mira, "new tower-" + index);
        }

        assertEquals(new OpenScreen(OpenScreen.BUILDS), ask(mira, sent, new Press(Press.BUILDS)));
        final BuildPage first = (BuildPage) ask(mira, sent, new FindBuilds("Tower", 0));
        assertEquals(60, first.getTotal());
        assertEquals(50, first.getBuilds().size());
        assertEquals(new BuildPage.Build("tower-69", List.of("Mira"), false, false, 0), first.getBuilds().getFirst());
        final BuildPage second = (BuildPage) ask(mira, sent, new FindBuilds("Tower", 50));
        assertEquals(10, second.getBuilds().size());
        assertEquals(new BuildPage.Build("tower-10", List.of(), false, false, 0), second.getBuilds().getLast());
        assertEquals(List.of("tower-69"), names((BuildPage) ask(mira, sent, new FindBuilds("mir", 0))));

        ask(mira, sent, new EnterBuild("castle"));
        assertEquals("castle", BuildNames.of(mira.getWorld()).orElseThrow());

        mira.addAttachment(plugin, Builders.PERMISSION, false);
        assertNull(ask(mira, sent, new FindBuilds("", 0)));
    }

    private static List<String> names(BuildPage page) {
        return page.getBuilds().stream().map(BuildPage.Build::getName).toList();
    }

    @Test
    @DisplayName("the newest picture of a build is kept, and the next build server has it and the order too")
    void keepsPictures() {
        final List<Object> sent = new ArrayList<>();
        final PlayerMock mira = join("Mira", sent);
        final byte[] old = {(byte) 0xFF, (byte) 0xD8, 1, 1};
        final byte[] newest = {(byte) 0xFF, (byte) 0xD8, 2, 2};
        builds(mira, "new castle");
        final String castle = mira.getWorld().getKey().toString();
        ask(mira, sent, BuildPicture.of(castle, 0, old));
        ask(mira, sent, BuildPicture.of(castle, 0, newest));
        ask(mira, sent, BuildPicture.of(castle, 0, new byte[]{1, 2, 3, 4}));
        ask(mira, sent, BuildPicture.of(castle, 0, new byte[BuildPicture.MOST_BYTES + 3]));
        builds(mira, "new Tower, 2.");
        // On its way while they changed builds
        ask(mira, sent, BuildPicture.of(castle, 0, old));
        assertNull(ask(mira, sent, new FindPicture("Tower, 2.")));

        restart();
        final PlayerMock theo = join("Theo", sent);
        final BuildPage page = (BuildPage) ask(theo, sent, new FindBuilds("", 0));
        assertEquals(List.of("Tower, 2.", "castle", "Camp structures"), names(page));
        final long taken = page.getBuilds().get(1).getPictured();
        assertEquals(BuildPicture.of("castle", taken, newest), ask(theo, sent, new FindPicture("castle")));

        builds(theo, "open Tower, 2.");
        ask(theo, sent, BuildPicture.of(theo.getWorld().getKey().toString(), 0, old));
        restart();
        final PlayerMock mirasReturn = join("Mira", sent);
        assertEquals(old[2], ((BuildPicture) ask(mirasReturn, sent, new FindPicture("Tower, 2."))).bytes().orElseThrow()[2]);
        assertEquals(newest[2], ((BuildPicture) ask(mirasReturn, sent, new FindPicture("castle"))).bytes().orElseThrow()[2]);
    }

    @Test
    @DisplayName("the mod's list is read again when the store was down")
    void readsTheListAgain() {
        builds(join("Mira"), "new castle");
        store.down = true;
        restart();
        final List<Object> sent = new ArrayList<>();
        final PlayerMock mira = join("Mira", sent);
        lastMessage(mira);

        assertNull(ask(mira, sent, new FindBuilds("", 0)));
        assertEquals("buildserver.build.list-failed", lastMessage(mira));

        store.down = false;
        assertEquals(new BuildPage("", 0, 2, 0, List.of("Camp structures", "castle").hashCode(), null, List.of(CAMP_STRUCTURES, new BuildPage.Build("castle", List.of(), false, false, 0))),
                ask(mira, sent, new FindBuilds("", 0)));
    }

    @Test
    @DisplayName("what is live is in the list, and becomes a build without its rules when someone opens it")
    void opensWhatIsLive() throws IOException {
        final Path spawn = assets.publish("spawn", null);
        Files.write(spawn.resolve("level.dat"), Worlds.level(1));
        Files.writeString(spawn.resolve("region.mca"), "old spawn");
        Files.writeString(spawn.resolve("dataPoints.json"), "points");
        Files.writeString(Files.createDirectories(spawn.resolve("playerdata")).resolve("mira.dat"), "items");
        assets.publish("bossworld", null);
        restart();
        final List<Object> sent = new ArrayList<>();
        final PlayerMock mira = join("Mira", sent);

        assertEquals(List.of(new BuildPage.Build("Spawn", List.of(), true, false, 0), CAMP_STRUCTURES), ((BuildPage) ask(mira, sent, new FindBuilds("", 0))).getBuilds());
        ask(mira, sent, new CreateBuild("spawn", null));
        assertEquals("buildserver.build.taken", lastMessage(mira));

        ask(mira, sent, new EnterBuild("Spawn"));
        assertEquals("Spawn", BuildNames.of(mira.getWorld()).orElseThrow());
        assertEquals("old spawn", Files.readString(file(mira.getWorld())));
        final Path world = mira.getWorld().getWorldPath();
        assertEquals("points", Files.readString(world.resolve("dataPoints.json")));
        assertFalse(Files.exists(world.resolve("level.dat")));
        assertFalse(Files.exists(world.resolve("playerdata")));
        assertEquals(70, mira.getWorld().getSpawnLocation().getBlockY());

        Files.writeString(file(mira.getWorld()), "new spawn");
        restart();
        assertEquals("new spawn", Files.readString(file(join("Mira").getWorld())));
    }

    @Test
    @DisplayName("a build that is live shows as such, and a copy can start from what is live")
    void showsWhatIsLive() throws IOException {
        final Path camp = assets.publish("templates/camp", "castle");
        Files.write(camp.resolve("level.dat"), Worlds.level(1));
        final Path overworld = camp.resolve("dimensions/minecraft/overworld");
        Files.writeString(Files.createDirectories(overworld.resolve("region")).resolve("r.0.0.mca"), "blocks");
        Files.writeString(overworld.resolve("region.mca"), "camp");
        Files.writeString(camp.resolve("dataPoints.json"), "points");
        restart();
        final List<Object> sent = new ArrayList<>();
        final PlayerMock mira = join("Mira", sent);

        ask(mira, sent, new FindBuilds("", 0));
        ask(mira, sent, new CreateBuild("tower", "castle"));
        settle();
        assertEquals("camp", Files.readString(file(mira.getWorld())));
        assertEquals("points", Files.readString(mira.getWorld().getWorldPath().resolve("dataPoints.json")));
        final BuildPage page = (BuildPage) ask(mira, sent, new FindBuilds("", 0));
        assertEquals(1, page.getLive());
        assertEquals(List.of(new BuildPage.Build("castle", List.of(), true, false, 0), new BuildPage.Build("tower", List.of("Mira"), false, false, 0), CAMP_STRUCTURES), page.getBuilds());
    }

    @Test
    @DisplayName("builds still work while nobody can tell what is live, and the list asks again")
    void withoutTheAssetStore() {
        assets.publish("spawn", null);
        assets.down = true;
        restart();
        final List<Object> sent = new ArrayList<>();
        final PlayerMock mira = join("Mira", sent);
        assertEquals(1, ((BuildPage) ask(mira, sent, new FindBuilds("", 0))).getTotal());
        assets.down = false;
        assertEquals(2, ((BuildPage) ask(mira, sent, new FindBuilds("", 0))).getTotal());
    }

    @Test
    @DisplayName("a new build has any name, starts as a copy, and leaves its builder in the same spot")
    void copies() throws IOException {
        final List<Object> sent = new ArrayList<>();
        final PlayerMock mira = join("Mira", sent);
        ask(mira, sent, new CreateBuild("Old spawn, 1.", null));
        final World old = mira.getWorld();
        assertEquals("Old spawn, 1.", BuildNames.of(old).orElseThrow());
        Files.writeString(file(old), "walls");
        final Path identity = old.getWorldPath().resolve("data/paper/metadata.dat");
        Files.createDirectories(identity.getParent());
        Files.writeString(identity, "id");
        mira.teleport(new Location(old, 10, 80, -5, 90, 0));

        ask(mira, sent, new CreateBuild("New spawn 新", "Old spawn, 1."));
        assertEquals("New spawn 新", BuildNames.of(mira.getWorld()).orElseThrow());
        assertEquals(new Location(mira.getWorld(), 10, 80, -5, 90, 0), mira.getLocation());
        assertEquals("walls", Files.readString(file(mira.getWorld())));
        assertFalse(Files.exists(mira.getWorld().getWorldPath().resolve("data/paper/metadata.dat")));
        assertEquals("walls", Files.readString(file(old)));

        restart();
        final PlayerMock theo = join("Theo", sent);
        ask(theo, sent, new CreateBuild("Third", "New spawn 新"));
        assertEquals("walls", Files.readString(file(theo.getWorld())));
        assertEquals(List.of("Third", "New spawn 新", "Old spawn, 1.", "Camp structures"), names((BuildPage) ask(theo, sent, new FindBuilds("", 0))));

        restart();
        final PlayerMock again = join("Theo");
        assertEquals("Third", BuildNames.of(again.getWorld()).orElseThrow());
        assertEquals("walls", Files.readString(file(again.getWorld())));
    }

    @Test
    @DisplayName("a name that only differs in capitals is taken, and one with control characters is refused")
    void refusesNames() {
        final List<Object> sent = new ArrayList<>();
        final PlayerMock mira = join("Mira", sent);
        builds(mira, "new castle");
        ask(mira, sent, new CreateBuild("Castle", null));
        assertEquals("buildserver.build.taken", lastMessage(mira));
        for (String name : List.of("", " castle", "a\nb", "§4castle", "x".repeat(33))) {
            ask(mira, sent, new CreateBuild(name, null));
            assertEquals("buildserver.build.bad-name", lastMessage(mira), name);
        }
        ask(mira, sent, new CreateBuild("tower", "gone"));
        assertEquals("buildserver.build.failed", lastMessage(mira));
        ask(mira, sent, new CreateBuild("tower", "tower"));
        assertEquals("buildserver.build.failed", lastMessage(mira));
        assertEquals("castle", BuildNames.of(mira.getWorld()).orElseThrow());
    }

    @Test
    @DisplayName("a copy that can't get the newest version fails, and leaves nothing in an empty build made after it")
    void failedCopies() throws IOException {
        final List<Object> sent = new ArrayList<>();
        final PlayerMock mira = join("Mira", sent);
        builds(mira, "new castle");
        final World castle = mira.getWorld();
        Files.writeString(file(castle), "walls");
        store.savesFail = true;
        ask(mira, sent, new CreateBuild("tower", "castle"));
        assertEquals("buildserver.build.failed", lastMessage(mira));
        store.savesFail = false;

        final Path leftover = castle.getWorldPath().resolveSibling("tower").resolve("region.mca");
        Files.createDirectories(leftover.getParent());
        Files.writeString(leftover, "walls");
        ask(mira, sent, new CreateBuild("tower", null));
        assertEquals("", Files.readString(file(mira.getWorld())));
    }

    @Test
    @DisplayName("someone who waits for a build can't ask for another one")
    void opensOneAtATime() {
        final PlayerMock mira = join("Mira");
        assertTrue(server.dispatchCommand(mira, "builds new castle"));
        assertTrue(server.dispatchCommand(mira, "builds new tower"));
        settle();
        assertEquals("castle", BuildNames.of(mira.getWorld()).orElseThrow());
        builds(mira, "new tower");
        assertEquals("tower", BuildNames.of(mira.getWorld()).orElseThrow());
    }

    @Test
    @DisplayName("a build opens on another machine as it was left, and its builder arrives where they were")
    void survivesTheServer() throws IOException {
        final PlayerMock mira = join("Mira");
        builds(mira, "new castle");
        final World castle = mira.getWorld();
        assertEquals("castle", BuildNames.of(castle).orElseThrow());
        Files.writeString(file(castle), "walls");
        mira.teleport(new Location(castle, 10, 80, -5, 90, 0));

        restart();
        final PlayerMock again = join("Mira");

        assertEquals("castle", BuildNames.of(again.getWorld()).orElseThrow());
        assertEquals(new Location(again.getWorld(), 10, 80, -5, 90, 0), again.getLocation());
        assertEquals("walls", Files.readString(file(again.getWorld())));
    }

    @Test
    @DisplayName("someone who connects again starts in their build, and someone new in the lobby")
    @Timeout(20)
    void startsInTheBuild() {
        builds(join("Mira"), "new castle");
        restart();
        assertEquals("castle", spawnOf("Mira").getWorld().getKey().getKey());
        assertEquals(Lobby.WORLD, spawnOf("Theo").getWorld().getKey().getKey());
    }

    /** Where the server puts a player who is still connecting. It asks on a thread of its own. */
    private Location spawnOf(String name) {
        final PlayerConfigurationConnection connection = mock();
        when(connection.getProfile()).thenReturn(server.createProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        final Location elsewhere = new Location(server.addSimpleWorld("elsewhere-" + name), 0, 0, 0);
        final CompletableFuture<Location> spawn = CompletableFuture.supplyAsync(() -> {
            final AsyncPlayerSpawnLocationEvent event = new AsyncPlayerSpawnLocationEvent(connection, elsewhere, true);
            event.callEvent();
            return event.getSpawnLocation();
        });
        while (!spawn.isDone()) {
            settle();
        }
        return spawn.join();
    }

    @Test
    @DisplayName("everyone who opens a build is in the same world")
    void shared() {
        final PlayerMock mira = join("Mira");
        final PlayerMock theo = join("Theo");
        builds(mira, "new castle");
        builds(theo, "open castle");
        assertEquals("castle", BuildNames.of(theo.getWorld()).orElseThrow());
        assertSame(mira.getWorld(), theo.getWorld());
    }

    @Test
    @DisplayName("someone new arrives in the lobby, and so does someone whose build is gone")
    void lobbyOtherwise() throws IOException {
        final PlayerMock mira = join("Mira");
        assertEquals(Lobby.WORLD, mira.getWorld().getKey().getKey());

        builds(mira, "new castle");
        server.getPluginManager().disablePlugin(plugin);
        MockBukkit.unmock();
        Folders.delete(storeFolder.resolve("build=castle"));
        start();
        assertEquals(Lobby.WORLD, join("Mira").getWorld().getKey().getKey());
    }

    @Test
    @DisplayName("it saves on a timer and when the last person leaves, but only what changed")
    void savesWhatChanged() throws IOException {
        final PlayerMock mira = join("Mira");
        final PlayerMock theo = join("Theo");
        builds(mira, "new castle");
        builds(theo, "open castle");
        final World castle = mira.getWorld();
        server.getScheduler().performTicks(5 * MINUTE + 10);
        store.saves.clear();

        Files.writeString(file(castle), "walls");
        server.getScheduler().performTicks(5 * MINUTE + 10);
        assertEquals(List.of("build=castle"), store.saves);
        server.getScheduler().performTicks(5 * MINUTE + 10);
        assertEquals(List.of("build=castle"), store.saves);

        Files.writeString(file(castle), "walls and a roof");
        mira.disconnect();
        assertEquals(1, store.saves.stream().filter("build=castle"::equals).count());
        theo.disconnect();
        assertEquals(2, store.saves.stream().filter("build=castle"::equals).count());
    }

    @Test
    @DisplayName("old versions are trimmed once the last person is gone and everything is saved")
    void trimsWhenEmpty() {
        final PlayerMock mira = join("Mira");
        final PlayerMock theo = join("Theo");
        builds(mira, "new castle");
        mira.disconnect();
        assertEquals(List.of(), store.trims);
        theo.disconnect();
        assertEquals(List.of(store.saves.size()), store.trims);
    }

    @Test
    @DisplayName("a file the server keeps rewriting does not count as a change")
    void countersAreNoChange() throws IOException {
        final PlayerMock mira = join("Mira");
        builds(mira, "new castle");
        store.saves.clear();
        final Path raids = Files.createDirectories(mira.getWorld().getWorldPath().resolve("data/minecraft")).resolve("raids.dat");
        Files.writeString(raids, "1");
        server.getScheduler().performTicks(5 * MINUTE + 10);
        assertFalse(store.saves.contains("build=castle"));

        mira.getWorld().setDifficulty(Difficulty.HARD);
        server.getScheduler().performTicks(5 * MINUTE + 10);
        assertTrue(store.saves.contains("build=castle"));
    }

    @Test
    @DisplayName("a build that can't be saved does not keep the others from being saved when the server stops")
    void oneFailure() throws IOException {
        final PlayerMock mira = join("Mira");
        final PlayerMock theo = join("Theo");
        builds(mira, "new castle");
        builds(theo, "new tower");
        for (PlayerMock player : List.of(mira, theo)) {
            Files.writeString(file(player.getWorld()), "walls");
        }
        ((SavedWorld) mira.getWorld()).broken = true;
        server.getPluginManager().disablePlugin(plugin);
        assertEquals("walls", Files.readString(storeFolder.resolve("build=tower/region.mca")));
        assertTrue(Files.exists(storeFolder.resolve("last-places")));
    }

    @Test
    @DisplayName("where builders were is saved again when it failed")
    void placesRetry() {
        final PlayerMock mira = join("Mira");
        builds(mira, "new castle");
        store.down = true;
        mira.disconnect();
        settle();
        store.down = false;
        restart();
        assertEquals("castle", BuildNames.of(join("Mira").getWorld()).orElseThrow());
    }

    @Test
    @DisplayName("a save that fails is tried again")
    void retries() throws IOException {
        final PlayerMock mira = join("Mira");
        builds(mira, "new castle");
        Files.writeString(file(mira.getWorld()), "walls");
        store.down = true;
        server.getScheduler().performTicks(5 * MINUTE + 10);
        store.down = false;
        server.getScheduler().performTicks(5 * MINUTE + 10);
        assertEquals("walls", Files.readString(storeFolder.resolve("build=castle/region.mca")));
    }

    @Test
    @DisplayName("a save asked for while another one runs follows it")
    void savesInTurn() throws IOException {
        final PlayerMock mira = join("Mira");
        store.hold = new CompletableFuture<>();
        builds(mira, "new castle");
        Files.writeString(file(mira.getWorld()), "walls");
        server.getScheduler().performTicks(5 * MINUTE + 10);
        assertEquals("", Files.readString(storeFolder.resolve("build=castle/region.mca")));

        store.hold.complete(null);
        settle();
        assertEquals("walls", Files.readString(storeFolder.resolve("build=castle/region.mca")));
    }

    @Test
    @DisplayName("a file that is removed from a build is gone when it opens again")
    void removedFiles() throws IOException {
        final PlayerMock mira = join("Mira");
        builds(mira, "new castle");
        final Path points = mira.getWorld().getWorldPath().resolve("dataPoints.json");
        Files.writeString(points, "{}");
        server.getScheduler().performTicks(5 * MINUTE + 10);
        assertTrue(Files.exists(storeFolder.resolve("build=castle/dataPoints.json")));
        Files.delete(points);
        restart();
        assertTrue(Files.notExists(storeFolder.resolve("build=castle/dataPoints.json")));
    }

    @Test
    @DisplayName("a builder is told why a build can't be opened or made, and can try again")
    void refusals() {
        final PlayerMock mira = join("Mira");
        builds(mira, "open castle");
        assertEquals("buildserver.build.missing", lastMessage(mira));
        builds(mira, "new " + "x".repeat(33));
        assertEquals("buildserver.build.bad-name", lastMessage(mira));
        store.down = true;
        builds(mira, "new castle");
        assertEquals("buildserver.build.failed", lastMessage(mira));
        store.down = false;
        builds(mira, "new castle");
        assertEquals("buildserver.build.opening", lastMessage(mira));
        builds(mira, "new castle");
        assertEquals("buildserver.build.taken", lastMessage(mira));
    }

    @Test
    @DisplayName("without the store, builders still get in and their places are not overwritten")
    void storeDown() {
        final PlayerMock mira = join("Mira");
        builds(mira, "new castle");
        restart();
        server.getPluginManager().disablePlugin(plugin);
        MockBukkit.unmock();

        store.down = true;
        start();
        assertEquals(Lobby.WORLD, join("Mira").getWorld().getKey().getKey());
        store.down = false;
        restart();
        assertEquals("castle", BuildNames.of(join("Mira").getWorld()).orElseThrow());
    }

    /** Has a store that outlives it. */
    public static class StoredPlugin extends BuildServerPlugin {

        private final BuildStore store;
        private final AssetStore assets;

        /** Objects, since MockBukkit's subclass of the plugin can't see the package's types. */
        public StoredPlugin(Object store, Object assets) {
            this.store = (BuildStore) store;
            this.assets = (AssetStore) assets;
        }

        /** Golem without any models. */
        static void startGolem() {
            Bukkit.getServicesManager().register(Forma.class, mock(Forma.class), MockBukkit.createMockPlugin("Golem"), ServicePriority.Normal);
        }

        static BuildServerPlugin load(BuildStore store, AssetStore assets) {
            startGolem();
            final BuildServerPlugin plugin = MockBukkit.loadWith(StoredPlugin.class, StoredPlugin.class.getResourceAsStream("/paper-plugin.yml"), store, assets);
            plugin.getConfig().set("pack-manifest", "");
            return plugin;
        }

        @Override
        BuildStore createStore() {
            return store;
        }

        @Override
        AssetStore createAssetStore() {
            return assets;
        }

        /** Mapper isn't there. */
        @Override
        void offerDatapointTags() {
        }

        @Override
        SchematicFormat createStructureFormat() {
            return new TextFormat();
        }
    }

    /** MockBukkit's own worlds have no folder and can't be saved. */
    static class SavedWorld extends WorldMock {

        private final Path folder;
        private boolean broken;

        SavedWorld(WorldCreator creator, Path folder) {
            super(creator);
            this.folder = folder;
        }

        @Override
        public Path getWorldPath() {
            return folder;
        }

        @Override
        public File getWorldFolder() {
            return folder.toFile();
        }

        /** MockBukkit doesn't tell of entities that come. */
        @Override
        public <T extends Entity> T spawn(Location at, Class<T> type, Consumer<? super T> change, SpawnReason reason, boolean random, boolean addPassengers) {
            final T added = super.spawn(at, type, change, reason, random, addPassengers);
            new EntityAddToWorldEvent(added, this).callEvent();
            return added;
        }

        /** MockBukkit loads no chunks, knows no block entities and takes long to copy one. */
        @Override
        public CompletableFuture<Chunk> getChunkAtAsync(int x, int z, boolean generate, boolean urgent) {
            final ChunkSnapshot blocks = mock(ChunkSnapshot.class, withSettings().stubOnly().defaultAnswer(call ->
                    getBlockData(x << 4 | call.<Integer>getArgument(0), call.getArgument(1), z << 4 | call.<Integer>getArgument(2))));
            final Chunk chunk = mock(Chunk.class);
            when(chunk.getX()).thenReturn(x);
            when(chunk.getZ()).thenReturn(z);
            when(chunk.getChunkSnapshot(false, false, false)).thenReturn(blocks);
            when(chunk.getTileEntities(false)).thenReturn(new BlockState[0]);
            when(chunk.getEntities()).thenReturn(getChunkAt(x, z).getEntities());
            return CompletableFuture.completedFuture(chunk);
        }

        @Override
        public void save(boolean flush) {
            if (broken) {
                throw new IllegalStateException("broken");
            }
            try {
                Files.createDirectories(folder);
                if (Files.notExists(file(this))) {
                    Files.createFile(file(this));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
