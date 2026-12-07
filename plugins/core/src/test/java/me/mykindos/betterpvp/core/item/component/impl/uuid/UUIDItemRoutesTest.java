package me.mykindos.betterpvp.core.item.component.impl.uuid;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.events.ClientQuitEvent;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.logging.LogAppender;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.LoggerFactory;
import me.mykindos.betterpvp.core.logging.PendingLog;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemEvent;
import me.mykindos.betterpvp.core.logging.item.RecordedItemTrail;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

/**
 * Pins the step of the item trail recorded for one tracked item on each way it can move. Each route records its step
 * once, naming the item, and still logs its ITEM_* action once while the menus read the logs.
 */
@DisplayName("Following a unique item")
class UUIDItemRoutesTest {

    private final UUID legendary = UUID.randomUUID();
    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private RecordedItemTrail recorded;
    private final List<PendingLog> logged = new CopyOnWriteArrayList<>();
    private final LogAppender appender = logged::add;
    private final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
    private ItemStack stack;
    private UuidWorldListener world;
    private UuidInventoryListener inventories;
    private UuidHolderListener holders;

    @BeforeEach
    void setUp() {
        final ItemRegistry registry = mock(ItemRegistry.class);
        when(registry.getKey(any(BaseItem.class)))
                .thenReturn(new NamespacedKey("core", "legendary"));
        when(itemFactory.getItemRegistry()).thenReturn(registry);
        stack = tracked();

        when(player.getName()).thenReturn("Holder");
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        final Location standing = location();
        when(player.getLocation()).thenReturn(standing);
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.iterator()).thenAnswer(call -> List.of(stack).listIterator());
        when(player.getInventory()).thenReturn(inventory);
        when(player.getItemOnCursor()).thenReturn(null);

        final UUIDController controller = new UUIDController(itemFactory, mock(ClientManager.class));
        recorded = new RecordedItemTrail(registry);
        final UuidItemTrail trail = new UuidItemTrail(controller, itemFactory, recorded.trail());
        world = new UuidWorldListener(itemFactory, controller, recorded.trail());
        inventories = new UuidInventoryListener(mock(Core.class), itemFactory, recorded.trail(), controller, trail);
        holders = new UuidHolderListener(itemFactory, recorded.trail(), controller, trail);
        LoggerFactory.getInstance().addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        LoggerFactory.getInstance().removeAppender(appender);
    }

    @Test
    @DisplayName("dropping it")
    void drop() {
        final PlayerDropItemEvent event = mock(PlayerDropItemEvent.class, RETURNS_DEEP_STUBS);
        when(event.getPlayer()).thenReturn(player);
        when(event.getItemDrop().getItemStack()).thenReturn(stack);

        world.onUUIDDrop(event);

        assertRecordedOnce(ItemAction.DROP);
    }

    @Test
    @DisplayName("picking it up")
    void pickup() {
        final EntityPickupItemEvent event = mock(EntityPickupItemEvent.class);
        final Item item = mock(Item.class);
        when(item.getItemStack()).thenReturn(stack);
        when(event.getItem()).thenReturn(item);
        when(event.getEntity()).thenReturn(player);

        world.onUUIDPickup(event);

        assertRecordedOnce(ItemAction.PICKUP);
    }

    @Test
    @DisplayName("dying with it")
    void death() {
        final PlayerDeathEvent event = mock(PlayerDeathEvent.class);
        when(event.getPlayer()).thenReturn(player);

        holders.onUUIDItemUserDeath(event);

        assertRecordedOnce(ItemAction.DEATH);
    }

    @Test
    @DisplayName("leaving it on the ground until it despawns")
    void despawn() {
        final ItemDespawnEvent event = mock(ItemDespawnEvent.class);
        final Item item = mock(Item.class);
        when(item.getItemStack()).thenReturn(stack);
        final Location where = location();
        when(item.getLocation()).thenReturn(where);
        when(event.getEntity()).thenReturn(item);

        world.onItemDespawn(event);

        assertRecordedOnce(ItemAction.DESPAWN);
    }

    @Test
    @DisplayName("a dispenser firing it")
    void dispense() {
        final BlockDispenseEvent event = mock(BlockDispenseEvent.class);
        final Block block = block();
        when(event.getItem()).thenReturn(stack);
        when(event.getBlock()).thenReturn(block);

        world.onBlockDispenseEvent(event);

        assertRecordedOnce(ItemAction.BLOCK_DISPENSE);
    }

    @Test
    @DisplayName("a hopper moving it")
    void hopper() {
        final InventoryMoveItemEvent event = mock(InventoryMoveItemEvent.class);
        final Inventory source = container(InventoryType.CHEST);
        final Inventory destination = container(InventoryType.HOPPER);
        when(destination.firstEmpty()).thenReturn(0);
        when(event.getSource()).thenReturn(source);
        when(event.getDestination()).thenReturn(destination);
        when(event.getItem()).thenReturn(stack);

        inventories.onInventoryMoveEvent(event);

        assertRecordedOnce(ItemAction.INVENTORY_MOVE);
    }

    @Test
    @DisplayName("shift-clicking it into a chest")
    void storeInChest() {
        final InventoryClickEvent event = mock(InventoryClickEvent.class);
        final Inventory chest = container(InventoryType.CHEST);
        final Inventory own = container(InventoryType.PLAYER);
        when(event.getWhoClicked()).thenReturn(player);
        when(event.getAction()).thenReturn(InventoryAction.MOVE_TO_OTHER_INVENTORY);
        when(event.getClickedInventory()).thenReturn(own);
        when(event.getInventory()).thenReturn(chest);
        when(event.getCurrentItem()).thenReturn(stack);

        inventories.onMoveToOtherInventory(event);

        assertRecordedOnce(ItemAction.CONTAINER_STORE);
    }

    @Test
    @DisplayName("shift-clicking it out of a chest")
    void retrieveFromChest() {
        final InventoryClickEvent event = mock(InventoryClickEvent.class);
        final Inventory chest = container(InventoryType.CHEST);
        when(event.getWhoClicked()).thenReturn(player);
        when(event.getAction()).thenReturn(InventoryAction.MOVE_TO_OTHER_INVENTORY);
        when(event.getClickedInventory()).thenReturn(chest);
        when(event.getInventory()).thenReturn(chest);
        when(event.getCurrentItem()).thenReturn(stack);

        inventories.onMoveToOtherInventory(event);

        assertRecordedOnce(ItemAction.RETRIEVE);
    }

    @Test
    @DisplayName("logging in and out with it")
    void loginAndLogout() {
        final Client client = mock(Client.class);
        holders.onPlayerLogin(new ClientJoinEvent(client, player));
        holders.onPlayerLogout(new ClientQuitEvent(client, player));

        assertRecordedOnce(ItemAction.LOGIN);
        assertRecordedOnce(ItemAction.LOGOUT);
    }

    private void assertRecordedOnce(ItemAction action) {
        final List<ItemEvent> steps = recorded.steps();
        final List<ItemEvent> matching = steps.stream()
                .filter(step -> step.action() == action && legendary.equals(step.item()))
                .toList();
        assertEquals(1, matching.size(), action + " should be recorded once. Recorded: "
                + steps.stream().map(ItemEvent::action).toList());
        assertEquals("core:legendary", matching.getFirst().itemKey());
        assertLoggedOnce("ITEM_" + action.name());
    }

    private void assertLoggedOnce(String action) {
        final long deadline = System.currentTimeMillis() + 2000;
        List<PendingLog> matching = List.of();
        while (System.currentTimeMillis() < deadline) {
            matching = logged.stream()
                    .filter(log -> action.equals(log.getAction()))
                    .filter(log -> legendary.toString().equals(log.getContext().get(LogContext.ITEM)))
                    .toList();
            if (!matching.isEmpty()) {
                break;
            }
            sleep();
        }
        sleep(); // a second log of the same action would have arrived by now
        matching = logged.stream()
                .filter(log -> action.equals(log.getAction()))
                .filter(log -> legendary.toString().equals(log.getContext().get(LogContext.ITEM)))
                .toList();
        if (matching.isEmpty()) {
            fail("No " + action + " was logged. Logged: " + logged.stream().map(PendingLog::getAction).toList());
        }
        assertEquals(1, matching.size(), action + " was logged more than once");
    }

    private static void sleep() {
        try {
            Thread.sleep(50);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private ItemStack tracked() {
        final ItemStack tracked = mock(ItemStack.class);
        when(tracked.getType()).thenReturn(Material.DIAMOND_SWORD);
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getComponent(UUIDProperty.class)).thenReturn(Optional.of(new UUIDProperty(legendary)));
        when(instance.getBaseItem()).thenReturn(mock(BaseItem.class));
        when(itemFactory.fromItemStack(tracked)).thenReturn(Optional.of(instance));
        return tracked;
    }

    // A Location holds its world weakly, so the world is kept here or it can be collected mid-test
    private static final World WORLD = mock(World.class);

    private static Location location() {
        when(WORLD.getName()).thenReturn("world");
        return new Location(WORLD, 10, 64, 10);
    }

    private static Block block() {
        final Block block = mock(Block.class);
        final Location where = location();
        when(block.getType()).thenReturn(Material.CHEST);
        when(block.getLocation()).thenReturn(where);
        return block;
    }

    private static Inventory container(InventoryType type) {
        final Inventory inventory = mock(Inventory.class);
        final Location spied = spy(location());
        final Block block = block();
        doReturn(block).when(spied).getBlock();
        when(inventory.getType()).thenReturn(type);
        when(inventory.getLocation()).thenReturn(spied);
        return inventory;
    }
}
