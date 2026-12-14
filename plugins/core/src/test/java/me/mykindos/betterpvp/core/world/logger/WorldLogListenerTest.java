package me.mykindos.betterpvp.core.world.logger;

import me.mykindos.betterpvp.core.Core;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.Zombie;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The world logger records blocks broken, placed, exploded and dispensed, items dropped, picked up and despawned, and
 * items moved in and out of containers, and holds them until the next save. A player inspecting a block looks its
 * history up instead of changing it.
 */
@DisplayName("The world log listener")
class WorldLogListenerTest {

    private final WorldLogRepository repository = mock(WorldLogRepository.class);
    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private WorldLogHandler handler;
    private WorldLogListener listener;
    private Inventory chest;
    private Inventory own;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("logged");
        player = server.addPlayer();
        handler = new WorldLogHandler(repository);
        // A Core that isn't enabled runs its tasks straight away
        listener = new WorldLogListener(mock(Core.class), handler);
        chest = inventory(InventoryType.CHEST, new Location(world, 10, 64, -3));
        own = inventory(InventoryType.PLAYER, null);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("breaking or placing a block logs it with the block's place, material and player")
    void breakAndPlace() {
        final Block block = world.getBlockAt(4, 70, -9);
        block.setType(Material.OAK_LOG);

        listener.onBreakBlock(new BlockBreakEvent(block, player));
        final BlockPlaceEvent place = mock(BlockPlaceEvent.class);
        when(place.getBlock()).thenReturn(block);
        when(place.getPlayer()).thenReturn(player);
        listener.onBlockPlace(place);

        final WorldLog broken = logs().get(0);
        assertEquals("BLOCK_BREAK", broken.getAction());
        assertEquals("logged", broken.getWorld());
        assertEquals(4, broken.getBlockX());
        assertEquals(70, broken.getBlockY());
        assertEquals(-9, broken.getBlockZ());
        assertEquals("OAK_LOG", broken.getMaterial());
        assertEquals(player.getName(), broken.getMetadata().get("PlayerName"));
        assertEquals(player.getUniqueId().toString(), broken.getMetadata().get("PlayerUUID"));
        assertTrue(broken.getTime() != null);
        assertEquals("BLOCK_PLACE", logs().get(1).getAction());
    }

    @Test
    @DisplayName("an explosion logs every block it destroys")
    void explosion() {
        final BlockExplodeEvent explosion = mock(BlockExplodeEvent.class);
        when(explosion.blockList()).thenReturn(List.of(world.getBlockAt(0, 64, 0), world.getBlockAt(1, 64, 0)));

        listener.onBlockExplode(explosion);

        assertEquals(2, logs().size());
        logs().forEach(log -> {
            assertEquals("BLOCK_EXPLODE", log.getAction());
            assertEquals("Explosion", log.getMetadata().get("Source"));
        });
        assertEquals(1, logs().get(1).getBlockX());
    }

    @Test
    @DisplayName("a dispenser firing an item logs the dispenser and the item")
    void dispense() {
        final ItemStack arrow = item(Material.ARROW);
        final BlockDispenseEvent dispense = mock(BlockDispenseEvent.class);
        when(dispense.getBlock()).thenReturn(world.getBlockAt(2, 65, 2));
        when(dispense.getItem()).thenReturn(arrow);

        listener.onBlockDispenseEvent(dispense);

        final WorldLog log = logs().getFirst();
        assertEquals("BLOCK_DISPENSE", log.getAction());
        assertSame(arrow, log.getItemStack());
        assertEquals(2, log.getBlockX());
    }

    @Test
    @DisplayName("items despawning, dropped by a player or picked up by a mob are logged where it happened")
    void loseItems() {
        final Item despawned = mock(Item.class);
        final ItemStack bread = item(Material.BREAD);
        when(despawned.getItemStack()).thenReturn(bread);
        final ItemDespawnEvent despawn = mock(ItemDespawnEvent.class);
        when(despawn.getEntity()).thenReturn(despawned);
        when(despawn.getLocation()).thenReturn(new Location(world, 7, 60, 7));
        listener.onItemDespawn(despawn);

        player.teleport(new Location(world, -5, 64, 5));
        final Item dropped = mock(Item.class);
        final ItemStack sword = item(Material.IRON_SWORD);
        when(dropped.getItemStack()).thenReturn(sword);
        final PlayerDropItemEvent drop = mock(PlayerDropItemEvent.class);
        when(drop.getPlayer()).thenReturn(player);
        when(drop.getItemDrop()).thenReturn(dropped);
        listener.onDropItem(drop);

        final Zombie zombie = world.spawn(new Location(world, 3, 64, 3), Zombie.class);
        final EntityPickupItemEvent pickup = mock(EntityPickupItemEvent.class);
        when(pickup.getEntity()).thenReturn(zombie);
        when(pickup.getItem()).thenReturn(dropped);
        listener.onEntityPickupItem(pickup);

        final WorldLog despawnLog = logs().get(0);
        assertEquals("ITEM_DESPAWN", despawnLog.getAction());
        assertEquals("BREAD", despawnLog.getMaterial());
        assertEquals(7, despawnLog.getBlockX());

        final WorldLog dropLog = logs().get(1);
        assertEquals("ENTITY_DROP_ITEM", dropLog.getAction());
        assertEquals("IRON_SWORD", dropLog.getMaterial());
        assertEquals(-5, dropLog.getBlockX());
        assertEquals(player.getName(), dropLog.getMetadata().get("PlayerName"));

        final WorldLog pickupLog = logs().get(2);
        assertEquals("ENTITY_PICKUP_ITEM", pickupLog.getAction());
        assertEquals("ZOMBIE", pickupLog.getMetadata().get("EntityType"));
        assertEquals(3, pickupLog.getBlockX());
    }

    @Test
    @DisplayName("taking an item out of a chest and closing it logs a withdrawal at the chest")
    void withdrawByClosing() {
        final ItemStack gold = item(Material.GOLD_INGOT);
        listener.onInventoryPickup(click(InventoryAction.PICKUP_ALL, chest, chest, gold, null));

        listener.onCloseInventory(close());

        final WorldLog log = logs().getFirst();
        assertEquals("CONTAINER_WITHDRAW_ITEM", log.getAction());
        assertSame(gold, log.getItemStack());
        assertEquals(10, log.getBlockX());
        assertEquals(-3, log.getBlockZ());
        assertEquals(player.getName(), log.getMetadata().get("PlayerName"));

        listener.onCloseInventory(close());
        assertEquals(1, logs().size());
    }

    @Test
    @DisplayName("picking up from the player's own inventory and closing logs nothing")
    void ownInventoryIsNotAWithdrawal() {
        listener.onInventoryPickup(click(InventoryAction.PICKUP_ALL, chest, own, item(Material.DIRT), null));

        listener.onCloseInventory(close());

        assertTrue(logs().isEmpty());
    }

    @Test
    @DisplayName("moving an item from a chest into the player's inventory logs a withdrawal, and back a deposit")
    void moveByCursor() {
        final ItemStack gold = item(Material.GOLD_INGOT);
        listener.onInventoryPickup(click(InventoryAction.PICKUP_ALL, chest, chest, gold, null));
        listener.onInventoryMove(click(InventoryAction.PLACE_ALL, chest, own, null, gold));

        listener.onInventoryPickup(click(InventoryAction.PICKUP_ALL, chest, own, gold, null));
        listener.onInventoryMove(click(InventoryAction.PLACE_ALL, chest, chest, null, gold));

        assertEquals(List.of("CONTAINER_WITHDRAW_ITEM", "CONTAINER_DEPOSIT_ITEM"), actions());
        listener.onCloseInventory(close());
        assertEquals(2, logs().size());
    }

    @Test
    @DisplayName("placing an item back where it came from, or into a crafting table, logs nothing")
    void movesThatStoreNothing() {
        final ItemStack gold = item(Material.GOLD_INGOT);
        listener.onInventoryPickup(click(InventoryAction.PICKUP_ALL, chest, chest, gold, null));
        listener.onInventoryMove(click(InventoryAction.PLACE_ALL, chest, chest, null, gold));

        final Inventory table = inventory(InventoryType.WORKBENCH, new Location(world, 0, 64, 0));
        listener.onInventoryPickup(click(InventoryAction.PICKUP_ALL, table, own, gold, null));
        listener.onInventoryMove(click(InventoryAction.PLACE_ALL, table, table, null, gold));

        assertTrue(logs().isEmpty());
    }

    @Test
    @DisplayName("shift clicking logs a deposit into the open chest, or a withdrawal out of it")
    void shiftClick() {
        listener.onMoveToOtherInventory(click(InventoryAction.MOVE_TO_OTHER_INVENTORY, chest, own,
                item(Material.DIAMOND), null));
        listener.onMoveToOtherInventory(click(InventoryAction.MOVE_TO_OTHER_INVENTORY, chest, chest,
                item(Material.EMERALD), null));

        assertEquals(List.of("CONTAINER_DEPOSIT_ITEM", "CONTAINER_WITHDRAW_ITEM"), actions());
        assertEquals(10, logs().getFirst().getBlockX());
    }

    @Test
    @DisplayName("shift clicking into a furnace logs nothing, and out of it a withdrawal")
    void furnaces() {
        final Inventory furnace = inventory(InventoryType.FURNACE, new Location(world, 20, 64, 20));

        listener.onMoveToOtherInventory(click(InventoryAction.MOVE_TO_OTHER_INVENTORY, furnace, own,
                item(Material.IRON_ORE), null));
        assertTrue(logs().isEmpty());

        listener.onMoveToOtherInventory(click(InventoryAction.MOVE_TO_OTHER_INVENTORY, furnace, furnace,
                item(Material.IRON_INGOT), null));
        assertEquals(List.of("CONTAINER_WITHDRAW_ITEM"), actions());
        assertEquals(20, logs().getFirst().getBlockX());
    }

    @Test
    @DisplayName("swapping a chest slot with the hotbar logs the item taken and the item put in its place")
    void hotbarSwap() {
        final ItemStack taken = item(Material.GOLDEN_APPLE);
        final ItemStack putIn = item(Material.COBBLESTONE);
        when(chest.getItem(4)).thenReturn(putIn);
        final InventoryClickEvent swap = click(InventoryAction.HOTBAR_SWAP, chest, chest, taken, null);
        when(swap.getSlot()).thenReturn(4);

        listener.onInventoryHotbar(swap);

        assertEquals(List.of("CONTAINER_WITHDRAW_ITEM", "CONTAINER_DEPOSIT_ITEM"), actions());
        assertSame(taken, logs().get(0).getItemStack());
        assertSame(putIn, logs().get(1).getItemStack());
    }

    @Test
    @DisplayName("cancelled clicks are ignored")
    void cancelledClicks() {
        final InventoryClickEvent pickup = click(InventoryAction.PICKUP_ALL, chest, chest, item(Material.GOLD_INGOT), null);
        when(pickup.isCancelled()).thenReturn(true);
        listener.onInventoryPickup(pickup);
        listener.onCloseInventory(close());

        final InventoryClickEvent shift = click(InventoryAction.MOVE_TO_OTHER_INVENTORY, chest, own,
                item(Material.DIAMOND), null);
        when(shift.isCancelled()).thenReturn(true);
        listener.onMoveToOtherInventory(shift);

        assertTrue(logs().isEmpty());
    }

    @Test
    @DisplayName("an item taken from a chest and placed by a cancelled click logs no move")
    void cancelledPlace() {
        final ItemStack gold = item(Material.GOLD_INGOT);
        listener.onInventoryPickup(click(InventoryAction.PICKUP_ALL, chest, chest, gold, null));
        final InventoryClickEvent place = click(InventoryAction.PLACE_ALL, chest, own, null, gold);
        when(place.isCancelled()).thenReturn(true);

        listener.onInventoryMove(place);

        assertTrue(logs().isEmpty());
    }

    @Test
    @DisplayName("an inspecting player's break or place is cancelled and looks the block up instead")
    void inspecting() {
        final Block block = world.getBlockAt(1, 64, 1);
        handler.getInspectingPlayers().add(player.getUniqueId());

        final BlockBreakEvent broken = new BlockBreakEvent(block, player);
        listener.onInspectBreak(broken);
        assertTrue(broken.isCancelled());
        assertSame(block, handler.getSession(player.getUniqueId()).getBlock());

        final Block other = world.getBlockAt(2, 64, 1);
        final BlockPlaceEvent place = mock(BlockPlaceEvent.class);
        when(place.getPlayer()).thenReturn(player);
        when(place.getBlock()).thenReturn(other);
        listener.onInspectPlace(place);
        verify(place).setCancelled(true);
        assertSame(other, handler.getSession(player.getUniqueId()).getBlock());
    }

    @Test
    @DisplayName("a player who isn't inspecting breaks blocks normally")
    void notInspecting() {
        final BlockBreakEvent broken = new BlockBreakEvent(world.getBlockAt(1, 64, 1), player);
        listener.onInspectBreak(broken);

        final BlockPlaceEvent place = mock(BlockPlaceEvent.class);
        when(place.getPlayer()).thenReturn(player);
        listener.onInspectPlace(place);

        assertFalse(broken.isCancelled());
        verify(place, never()).setCancelled(true);
    }

    @Test
    @DisplayName("the pending logs are saved together and cleared, and nothing is saved when there are none")
    void saves() {
        listener.saveWorldLogs();
        verify(repository, never()).saveLogs(anyList());

        listener.onBreakBlock(new BlockBreakEvent(world.getBlockAt(0, 64, 0), player));
        listener.onBreakBlock(new BlockBreakEvent(world.getBlockAt(1, 64, 0), player));
        final List<WorldLog> pending = new ArrayList<>(logs());
        listener.saveWorldLogs();

        verify(repository).saveLogs(pending);
        assertTrue(logs().isEmpty());
    }

    private List<WorldLog> logs() {
        return handler.getPendingLogs();
    }

    private List<String> actions() {
        return logs().stream().map(WorldLog::getAction).toList();
    }

    private InventoryClickEvent click(InventoryAction action, Inventory top, Inventory clicked,
                                      ItemStack current, ItemStack cursor) {
        final InventoryClickEvent click = mock(InventoryClickEvent.class);
        when(click.getWhoClicked()).thenReturn(player);
        when(click.getAction()).thenReturn(action);
        when(click.getInventory()).thenReturn(top);
        when(click.getClickedInventory()).thenReturn(clicked);
        when(click.getCurrentItem()).thenReturn(current);
        when(click.getCursor()).thenReturn(cursor);
        when(click.getSlotType()).thenReturn(InventoryType.SlotType.CONTAINER);
        return click;
    }

    private InventoryCloseEvent close() {
        final InventoryCloseEvent close = mock(InventoryCloseEvent.class);
        when(close.getPlayer()).thenReturn(player);
        return close;
    }

    private static Inventory inventory(InventoryType type, Location location) {
        final Inventory inventory = mock(Inventory.class);
        when(inventory.getType()).thenReturn(type);
        when(inventory.getLocation()).thenReturn(location);
        return inventory;
    }

    /** An item without metadata, since reading real metadata needs the server's own item classes. */
    private static ItemStack item(Material material) {
        final ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(material);
        when(item.clone()).thenReturn(item);
        return item;
    }
}
