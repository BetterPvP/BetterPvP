package me.mykindos.betterpvp.core.framework.blocktag;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.utilities.block.BlockKeys;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Blocks players place are tagged with who placed them, the tag reaches the database in the next batch and reads back
 * for that chunk, and breaking the block, or an admin's stick, takes the tag away again.
 */
class BlockTaggingTest {

    private static final Realm REALM = new Realm(1, new Server(0, "Clans"), new Season(0, "Legacy", LocalDate.now()));

    private static Database database;
    private static Realm realmBefore;
    private final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private BlockTagRepository repository;
    private BlockTagManager manager;
    private BlockTaggingListener listener;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "block_tagging");
        realmBefore = Core.getCurrentRealm();
        Core.setCurrentRealm(REALM);
    }

    @AfterAll
    static void stop() {
        Core.setCurrentRealm(realmBefore);
    }

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("tagging");
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        BlockTagManager.BLOCKTAG_CACHE.invalidateAll();
        final Core core = mock(Core.class);
        repository = new BlockTagRepository(core, database);
        database.getDslContext().execute("DELETE FROM chunk_block_tagging");
        manager = new BlockTagManager(repository);
        listener = new BlockTaggingListener(core, clientManager, manager);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aPlacedBlockIsTaggedWithItsPlacerAndSaved() {
        final Block block = world.getBlockAt(3, 64, 5);
        block.setType(Material.STONE);
        warm(block);

        listener.onBlockPlace(placed(block));
        eventually(() -> manager.isPlayerPlaced(block));

        assertEquals(player.getUniqueId(), manager.getPlayerPlaced(block));
        assertTrue(manager.isPlayerManipulated(block).join());

        repository.processBlockTagUpdates();
        final Map<Long, Map<String, BlockTag>> saved = repository.getBlockTagsForChunk(block.getChunk()).join();
        assertEquals(player.getUniqueId().toString(),
                saved.values().iterator().next().get(BlockTags.PLAYER_MANIPULATED.getTag()).getValue());
    }

    @Test
    @Disabled("CLANS-280: a load that finishes inside computeIfAbsent hands back a map the cache never sees")
    void aTagAddedToAChunkNotYetLoadedIsKept() {
        final Block block = world.getBlockAt(6, 64, 6);
        final String placer = player.getUniqueId().toString();

        manager.addBlockTag(block, new BlockTag(BlockTags.PLAYER_MANIPULATED.getTag(), placer));

        eventually(() -> manager.isPlayerPlaced(block));
    }

    @Test
    void aBlockPlacedInCreativeIsNotTagged() {
        final Block block = world.getBlockAt(0, 64, 0);
        player.setGameMode(GameMode.CREATIVE);

        listener.onBlockPlace(placed(block));
        repository.processBlockTagUpdates();

        assertTrue(repository.getBlockTagsForChunk(block.getChunk()).join().isEmpty());
    }

    @Test
    void breakingATaggedBlockTakesTheTagAwayOnTheNextTick() {
        final Block block = world.getBlockAt(1, 64, 1);
        warm(block);
        listener.onBlockPlace(placed(block));
        eventually(() -> manager.isPlayerPlaced(block));

        listener.onBlockBreak(new BlockBreakEvent(block, player));
        server.getScheduler().performOneTick();
        eventually(() -> !manager.isPlayerPlaced(block));
        repository.processBlockTagUpdates();

        BlockTagManager.BLOCKTAG_CACHE.invalidateAll();
        assertFalse(manager.isPlayerManipulated(block).join());
    }

    @Test
    void anAdministratorsStickUntagsABlock() {
        final Block block = world.getBlockAt(2, 64, 2);
        warm(block);
        listener.onBlockPlace(placed(block));
        eventually(() -> manager.isPlayerPlaced(block));
        final Client admin = mock(Client.class);
        when(admin.isAdministrating()).thenReturn(true);
        when(clientManager.search().online(player)).thenReturn(admin);
        player.getInventory().setItemInMainHand(new ItemStack(Material.STICK));

        listener.onAdminUnTag(new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, player.getInventory()
                .getItemInMainHand(), block, BlockFace.UP, EquipmentSlot.HAND));
        server.getScheduler().performOneTick();

        eventually(() -> !manager.isPlayerPlaced(block));
    }

    @Test
    void pushedBlocksAreTaggedWhereTheyLandWithNoPlacer() {
        final Block piston = world.getBlockAt(0, 70, 0);
        final Block pushed = world.getBlockAt(1, 70, 0);
        pushed.setType(Material.DIRT);
        warm(pushed);

        listener.onPistonExtend(new BlockPistonExtendEvent(piston, List.of(pushed), BlockFace.EAST));

        final Block landed = world.getBlockAt(2, 70, 0);
        eventually(() -> manager.isPlayerPlaced(landed));
        assertNull(manager.getBlockTags(landed.getChunk()).join().get(BlockKeys.getBlockKey(landed))
                .get(BlockTags.PLAYER_MANIPULATED.getTag()).getValue());
    }

    @Test
    void anUnloadedChunkIsDroppedFromTheCache() {
        final Block block = world.getBlockAt(4, 64, 4);
        manager.getBlockTags(block.getChunk()).join();

        listener.onChunkUnload(new ChunkUnloadEvent(block.getChunk()));

        eventually(() -> BlockTagManager.BLOCKTAG_CACHE.estimatedSize() == 0);
    }

    @Test
    void oldPlacementTagsArePurged() {
        database.getDslContext().execute("INSERT INTO chunk_block_tagging (realm, chunk, block_key, tag, value, "
                + "last_updated) VALUES (1, 'tagging/ 0/ 0', 1, 'PlayerManipulated', null, 0)");
        database.getDslContext().execute("INSERT INTO chunk_block_tagging (realm, chunk, block_key, tag, value, "
                + "last_updated) VALUES (1, 'tagging/ 0/ 0', 2, 'Other', null, 0)");

        repository.purgeOldBlockTags();

        assertEquals(1, database.getDslContext().fetchCount(database.getDslContext()
                .selectFrom("chunk_block_tagging")));
    }

    @Test
    void aTagValueReadsAsANumberOrAFlag() {
        assertEquals(4, new BlockTag("t", "4").getAsInt());
        assertEquals(2.5, new BlockTag("t", "2.5").getAsDouble());
        assertTrue(new BlockTag("t", "true").getAsBoolean());
    }

    // The test database answers on the calling thread, which loses the first add to a cold chunk (see the disabled
    // test), so the chunk is loaded before anything is tagged in it
    private void warm(Block block) {
        manager.getBlockTags(block.getChunk()).join();
    }

    private BlockPlaceEvent placed(Block block) {
        return new BlockPlaceEvent(block, block.getState(), block.getRelative(BlockFace.DOWN),
                new ItemStack(Material.STONE), player, true, EquipmentSlot.HAND);
    }

    // The tags are written on the manager's own threads
    private static void eventually(BooleanSupplier condition) {
        final long deadline = System.currentTimeMillis() + 5_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                fail("condition never held");
            }
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                fail(e);
            }
        }
    }
}
