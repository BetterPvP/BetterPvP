package me.mykindos.betterpvp.core.menu.impl;

import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.inventory.inventoryaccess.component.AdventureComponentWrapper;
import me.mykindos.betterpvp.core.inventory.item.Item;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.inventory.window.Window;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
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

import java.util.List;
import java.util.stream.IntStream;

import static me.mykindos.betterpvp.core.menu.MenuText.name;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The pickers other menus open: one of a row of items, and a scrolling band. The colour and pattern pickers build their
 * items through InvUI's item builder, which needs the server's internals, so they can't open here.
 */
class SelectionMenusTest {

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
    void theRowOfChoicesScrollsOneAtATimeAndStopsAtEitherEnd() {
        new GuiSelectOne(stones(10)).show(player);
        assertEquals(1, MenuWindows.shown(player).getItem(1).getAmount());
        assertEquals(7, MenuWindows.shown(player).getItem(7).getAmount());

        MenuWindows.click(player, 8, ClickType.LEFT);
        assertEquals(2, MenuWindows.shown(player).getItem(1).getAmount());

        for (int i = 0; i < 5; i++) {
            MenuWindows.click(player, 8, ClickType.LEFT);
        }
        assertEquals(10, MenuWindows.shown(player).getItem(7).getAmount(), "stops with the last choice in view");

        MenuWindows.click(player, 0, ClickType.LEFT);
        assertEquals(3, MenuWindows.shown(player).getItem(1).getAmount());
    }

    @Test
    void aBandScrollsARowAtATimeBetweenItsArrows() {
        final HorizontalScrollGui band = new HorizontalScrollGui(5, 1);
        band.setItems(stones(6));
        Window.single().setTitle(new AdventureComponentWrapper(Component.text("Band"))).setGui(band).build(player).open();

        Inventory shown = MenuWindows.shown(player);
        assertEquals(1, shown.getItem(1).getAmount());
        assertEquals("core.menu.button.cannot-scroll.name", name(shown.getItem(0)));
        assertEquals("core.menu.button.scroll-right.name", name(shown.getItem(4)));

        MenuWindows.click(player, 4, ClickType.LEFT);

        shown = MenuWindows.shown(player);
        assertEquals(4, shown.getItem(1).getAmount());
        assertEquals("core.menu.button.scroll-left.name", name(shown.getItem(0)));
        assertEquals("core.menu.button.cannot-scroll.name", name(shown.getItem(4)));
    }

    private static List<Item> stones(int count) {
        return IntStream.rangeClosed(1, count)
                .<Item>mapToObj(amount -> new SimpleItem(ItemView.of(new ItemStack(Material.STONE, amount))))
                .toList();
    }
}
