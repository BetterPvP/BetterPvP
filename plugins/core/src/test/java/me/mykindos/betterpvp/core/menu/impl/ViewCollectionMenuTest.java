package me.mykindos.betterpvp.core.menu.impl;

import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.inventory.item.Item;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static me.mykindos.betterpvp.core.menu.MenuText.name;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A collection laid out fourteen to a page, with page arrows either side of a back button. */
class ViewCollectionMenuTest {

    private static final int FIRST_CONTENT = 10;
    private static final int BACKWARD = 30;
    private static final int BACK = 31;
    private static final int FORWARD = 32;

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

    @Test
    void theArrowsTurnPagesAndSayWhereTheyLead() {
        new ViewCollectionMenu("Loot", stones(30), null).show(player);

        Inventory shown = MenuWindows.shown(player);
        assertEquals(1, shown.getItem(FIRST_CONTENT).getAmount());
        assertEquals("core.menu.button.next-page.name (2/3)", name(shown.getItem(FORWARD)));
        assertEquals("core.menu.button.no-previous-page.name", name(shown.getItem(BACKWARD)));

        MenuWindows.click(player, FORWARD, ClickType.LEFT);
        MenuWindows.click(player, FORWARD, ClickType.LEFT);

        shown = MenuWindows.shown(player);
        assertEquals(29, shown.getItem(FIRST_CONTENT).getAmount(), "the last page starts at the 29th item");
        assertNull(shown.getItem(FIRST_CONTENT + 2), "and holds only two");
        assertEquals("core.menu.button.no-next-page.name", name(shown.getItem(FORWARD)));
        assertEquals("core.menu.button.previous-page.name (2/3)", name(shown.getItem(BACKWARD)));

        MenuWindows.click(player, BACKWARD, ClickType.LEFT);
        assertEquals(15, MenuWindows.shown(player).getItem(FIRST_CONTENT).getAmount());
    }

    @Test
    void withNothingBeforeItTheBackButtonCloses() {
        new ViewCollectionMenu("Loot", stones(3), null).show(player);
        assertEquals("core.menu.button.close.name", name(MenuWindows.shown(player).getItem(BACK)));

        MenuWindows.click(player, BACK, ClickType.LEFT);

        assertThrows(IllegalStateException.class, () -> MenuWindows.shown(player));
    }

    @Test
    void theBackButtonReturnsToTheMenuItCameFrom() {
        final List<Boolean> answers = new ArrayList<>();
        final ConfirmationMenu previous = new ConfirmationMenu("Salvage it?", answers::add);
        new ViewCollectionMenu("Loot", stones(3), previous).show(player);
        assertEquals("core.menu.button.back.name", name(MenuWindows.shown(player).getItem(BACK)));

        MenuWindows.click(player, BACK, ClickType.LEFT);

        assertEquals(Material.LIME_CONCRETE, MenuWindows.shown(player).getItem(10).getType());
    }

    /** Stones whose stack size is their place in the collection, counting from one. */
    private static List<Item> stones(int count) {
        return IntStream.rangeClosed(1, count)
                .<Item>mapToObj(amount -> new SimpleItem(ItemView.of(new ItemStack(Material.STONE, amount))))
                .toList();
    }
}
