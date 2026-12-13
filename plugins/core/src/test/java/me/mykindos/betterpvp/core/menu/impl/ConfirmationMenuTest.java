package me.mykindos.betterpvp.core.menu.impl;

import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("A confirmation menu asks yes or no, and answers once the player picks")
class ConfirmationMenuTest {

    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    // Repeated, as each repetition is a new server and windows have to keep working on every one
    @RepeatedTest(value = 3, name = "{displayName} ({currentRepetition})")
    @DisplayName("the window shows yes on the left and no on the right, and clicking yes answers yes")
    void clickingYesAnswersYes() {
        final List<Boolean> answers = new ArrayList<>();
        new ConfirmationMenu("Salvage it?", answers::add).show(player);

        final Inventory shown = MenuWindows.shown(player);
        assertEquals(45, shown.getSize());
        assertEquals(Material.LIME_CONCRETE, shown.getItem(10).getType());
        assertEquals(Material.RED_CONCRETE, shown.getItem(16).getType());
        assertEquals(Material.REDSTONE_TORCH, shown.getItem(22).getType());

        assertTrue(MenuWindows.click(player, 10, ClickType.LEFT).isCancelled());

        assertEquals(List.of(true), answers);
        assertEquals(InventoryType.CRAFTING, player.getOpenInventory().getType());
    }

    @RepeatedTest(value = 2, name = "{displayName} ({currentRepetition})")
    @DisplayName("the border does nothing, and clicking no answers no and closes the window")
    void clickingNoAnswersNo() {
        final List<Boolean> answers = new ArrayList<>();
        new ConfirmationMenu("Salvage it?", answers::add).show(player);

        MenuWindows.click(player, 0, ClickType.LEFT);
        assertEquals(List.of(), answers);

        MenuWindows.click(player, 16, ClickType.LEFT);

        assertEquals(List.of(false), answers);
        assertThrows(IllegalStateException.class, () -> MenuWindows.shown(player));
    }
}
