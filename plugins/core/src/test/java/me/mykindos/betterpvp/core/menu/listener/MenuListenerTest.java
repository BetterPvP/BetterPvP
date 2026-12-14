package me.mykindos.betterpvp.core.menu.listener;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.button.filter.RaritySearchButton;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Clicks in a menu go through a short per-slot cooldown, and a click inside it is dropped rather than run twice. */
class MenuListenerTest {

    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final MenuListener listener = new MenuListener(mock(Core.class), cooldowns);
    private final AtomicInteger presses = new AtomicInteger();
    private ServerMock server;
    private PlayerMock player;
    private Row row;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        player = server.addPlayer();
        row = new Row();
        row.setItem(0, new SimpleItem(ItemView.of(new ItemStack(Material.STONE)), click -> presses.incrementAndGet()));
        row.show(player);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aClickOutsideItsCooldownRuns() {
        cooldownFree(true);

        click(0);

        assertEquals(1, presses.get());
        assertFalse(row.isFrozen());
        verify(cooldowns).use(eq(player), eq("Button Click 0"), eq(0.1), anyBoolean(), anyBoolean(), anyBoolean(),
                any(), anyInt(), any());
    }

    @Test
    void aClickInsideItsCooldownIsDroppedAndTheMenuThawsAfter() {
        cooldownFree(false);

        final InventoryClickEvent event = click(0);

        assertEquals(0, presses.get());
        assertTrue(event.isCancelled());
        assertFalse(row.isFrozen(), "the next click isn't held up");
    }

    @Test
    void aButtonCanAskForALongerCooldown() {
        cooldownFree(true);
        final AtomicReference<ItemRarity> rarity = new AtomicReference<>();
        row.setItem(1, new RaritySearchButton(rarity::get, rarity::set, () -> { }));

        click(1);

        verify(cooldowns).use(eq(player), eq("Button Click 1"), eq(0.4), anyBoolean(), anyBoolean(), anyBoolean(),
                any(), anyInt(), any());
    }

    @Test
    void aSpectatorsClickIsLetThroughToTheMenu() {
        cooldownFree(true);
        player.setGameMode(GameMode.SPECTATOR);
        final InventoryClickEvent event = event(0);
        event.setCancelled(true);

        listener.onClickStart(event);

        assertFalse(event.isCancelled());
    }

    @Test
    void clicksOutsideAMenuAreLeftAlone() {
        player.closeInventory();

        listener.onClickStart(event(0));
        listener.onPostClick(event(0));
        listener.onPlayerLogin(new PlayerJoinEvent(player, Component.empty()));
        listener.onPlayerQuit(new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));

        verifyNoInteractions(cooldowns);
    }

    private void cooldownFree(boolean free) {
        when(cooldowns.use(any(), anyString(), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(), any(), anyInt(),
                any())).thenReturn(free);
    }

    /** Runs a click as the server would: the listener first, then the menu, then the listener's last look. */
    private InventoryClickEvent click(int slot) {
        final InventoryClickEvent event = event(slot);
        listener.onClickStart(event);
        Bukkit.getPluginManager().callEvent(event);
        listener.onPostClick(event);
        return event;
    }

    private InventoryClickEvent event(int slot) {
        final Inventory top = player.getOpenInventory().getTopInventory();
        final InventoryView view = mock(InventoryView.class);
        when(view.getTopInventory()).thenReturn(top);
        when(view.getBottomInventory()).thenReturn(player.getInventory());
        when(view.getPlayer()).thenReturn(player);
        when(view.convertSlot(slot)).thenReturn(slot);
        when(view.getInventory(slot)).thenReturn(top);
        when(view.getSlotType(slot)).thenReturn(InventoryType.SlotType.CONTAINER);
        return new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, slot, ClickType.LEFT,
                InventoryAction.PICKUP_ALL);
    }

    private static final class Row extends AbstractGui implements Windowed {

        private Row() {
            super(9, 1);
        }

        @Override
        public @NotNull Component getTitle() {
            return Component.text("Row");
        }
    }
}
