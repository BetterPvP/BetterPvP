package me.mykindos.betterpvp.core.client.rewards;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientSQLLayer;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemInstanceView;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The rewards box: /rewards opens the player's box when it holds items and saves it when closed, a left click claims
 * an item into the inventory, and a full inventory claims nothing.
 */
class RewardsTest {

    private static final int FIRST_LISTED = 10;

    private ServerMock server;
    private PlayerMock player;
    private Client client;
    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final ClientSQLLayer sql = mock(ClientSQLLayer.class);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private RewardsCommand command;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        player = server.addPlayer("Steve");
        final String id = player.getUniqueId().toString();
        client = new Client(1, new Gamer(1, id), id, "Steve", Rank.PLAYER);
        when(itemFactory.fromItemStack(any(ItemStack.class))).thenAnswer(call -> {
            final ItemStack stack = call.getArgument(0);
            final ItemInstance instance = mock(ItemInstance.class);
            final ItemInstanceView view = mock(ItemInstanceView.class);
            when(view.get()).thenReturn(stack.clone());
            when(instance.getView()).thenReturn(view);
            when(instance.getComponent(UUIDProperty.class)).thenReturn(Optional.empty());
            return Optional.of(instance);
        });
        when(sql.updateClientRewards(any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        // Enabled, so the command hands the menu to the main thread as it does on a live server
        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        command = new RewardsCommand(core, sql, itemFactory, mock(ItemTrail.class), cooldowns);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Claiming an item moves it from the box into the inventory and empties its slot")
    void claimAnItem() {
        final RewardBox box = box(new ItemStack(Material.DIAMOND, 3), new ItemStack(Material.EMERALD));
        final GuiRewardBox menu = new GuiRewardBox(box, itemFactory, mock(ItemTrail.class), null);
        menu.show(player);
        assertTrue(box.isLocked(), "an open box is locked");
        assertEquals("core.menu.reward.title", ((TranslatableComponent) menu.getTitle()).key());
        assertEquals(Material.DIAMOND, MenuWindows.shown(player).getItem(FIRST_LISTED).getType());

        MenuWindows.click(player, FIRST_LISTED, ClickType.RIGHT);
        assertEquals(2, box.getContents().size(), "only a left click claims");
        MenuWindows.click(player, FIRST_LISTED, ClickType.LEFT);

        assertEquals(List.of(new ItemStack(Material.EMERALD)), box.getContents());
        assertTrue(player.getInventory().contains(new ItemStack(Material.DIAMOND, 3)));
    }

    @Test
    @DisplayName("A full inventory claims nothing and tells the player why")
    void fullInventory() {
        final RewardBox box = box(new ItemStack(Material.DIAMOND));
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.DIRT));
        }
        new GuiRewardBox(box, itemFactory, mock(ItemTrail.class), null).show(player);

        MenuWindows.click(player, FIRST_LISTED, ClickType.LEFT);

        assertEquals(1, box.getContents().size());
        assertEquals("core.rewards.inventory_full", key(player.nextComponentMessage()));
    }

    @Test
    @DisplayName("An item already gone from the box closes the menu instead of being claimed twice")
    void itemAlreadyClaimed() {
        final RewardBox box = box(new ItemStack(Material.DIAMOND));
        new GuiRewardBox(box, itemFactory, mock(ItemTrail.class), null).show(player);
        box.getContents().clear();

        MenuWindows.click(player, FIRST_LISTED, ClickType.LEFT);

        assertFalse(player.getInventory().contains(Material.DIAMOND));
        assertThrows(IllegalStateException.class, () -> MenuWindows.shown(player));
    }

    @Test
    @DisplayName("/rewards opens a box with items and saves it on close, then unlocks it")
    void commandOpensAndSaves() {
        final RewardBox box = box(new ItemStack(Material.DIAMOND));
        when(sql.getRewardBox(client)).thenReturn(box);
        when(cooldowns.use(player, "Inventory", 1, false, false)).thenReturn(true);

        command.execute(player, client);
        // The box is read off the main thread, and the menu opens on the main thread's next tick
        eventually(() -> {
            server.getScheduler().performOneTick();
            return isShowing();
        });
        player.closeInventory();

        verify(sql).updateClientRewards(client, box);
        assertFalse(box.isLocked());
        assertEquals("rewards", command.getName());
        assertEquals("core.command.rewards.description", command.getDescription());
        assertTrue(command.getAliases().contains("inventory"));
    }

    @Test
    @DisplayName("/rewards with an empty box says so, and on cooldown it waits")
    void commandEmptyOrCooling() {
        when(sql.getRewardBox(client)).thenReturn(new RewardBox());
        when(cooldowns.use(player, "Inventory", 1, false, false)).thenReturn(true, false);

        command.execute(player, client);
        eventually(() -> player.nextComponentMessage() instanceof Component message
                && "core.command.rewards.none".equals(key(message)));
        command.execute(player, client);

        assertEquals("core.command.rewards.cooldown", key(player.nextComponentMessage()));
        verify(sql, never()).updateClientRewards(any(), any());
    }

    @Test
    @DisplayName("A box that can't be read comes out empty, and an empty box saves as an empty list")
    void readAndSerialize() {
        final RewardBox box = box(new ItemStack(Material.DIAMOND));
        box.read("not base64!");
        assertTrue(box.getContents().isEmpty());
        box.read(null);
        assertTrue(box.getContents().isEmpty());

        final String saved = box.serialize();
        final RewardBox copy = new RewardBox();
        copy.read(saved);
        assertTrue(copy.getContents().isEmpty());
    }

    private boolean isShowing() {
        try {
            return MenuWindows.shown(player).getSize() == 54;
        } catch (IllegalStateException notYet) {
            return false;
        }
    }

    private static RewardBox box(ItemStack... items) {
        final RewardBox box = new RewardBox();
        box.setContents(new ArrayList<>(List.of(items)));
        return box;
    }

    private static void eventually(BooleanSupplier condition) {
        final long deadline = System.currentTimeMillis() + 5_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("timed out waiting");
            }
            Thread.onSpinWait();
        }
    }

    private static String key(Component component) {
        if (component instanceof TranslatableComponent translatable && !translatable.key().startsWith("core.prefix")) {
            return translatable.key();
        }
        for (Component child : component.children()) {
            final String key = key(child);
            if (key != null) {
                return key;
            }
        }
        return null;
    }
}
