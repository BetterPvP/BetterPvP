package me.mykindos.betterpvp.core.world.menu;

import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.world.WorldHandler;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldType;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

/**
 * The world creation menu sets up a world's dimension and type with cycling buttons, and only creates it once the
 * builder confirms. MockBukkit can't create a world, so the confirmed path isn't covered here.
 */
@DisplayName("The world creation menu")
class GuiCreateWorldTest {

    private ServerMock server;
    private PlayerMock builder;
    private GuiCreateWorld gui;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        builder = server.addPlayer("Builder");
        gui = new GuiCreateWorld(mock(WorldHandler.class), "fresh_world", null);
        gui.show(builder);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("offers seed, void, dimension, type, structures, hardcore, back and create")
    void layout() {
        final Inventory shown = MenuWindows.shown(builder);

        assertEquals(45, shown.getSize());
        assertEquals(Material.GRASS_BLOCK, shown.getItem(14).getType());
        assertEquals(Material.SMALL_AMETHYST_BUD, shown.getItem(16).getType());
        assertEquals(Material.GREEN_CONCRETE, shown.getItem(44).getType());
        assertEquals("fresh_world", gui.getCreator().name());
    }

    @Test
    @DisplayName("cycling the dimension and the type sets them on the world to be made, both ways round")
    void cycles() {
        MenuWindows.click(builder, 14, ClickType.LEFT);
        assertEquals(World.Environment.NETHER, gui.getCreator().environment());
        assertEquals(Material.NETHERRACK, MenuWindows.shown(builder).getItem(14).getType());

        MenuWindows.click(builder, 14, ClickType.LEFT);
        MenuWindows.click(builder, 14, ClickType.LEFT);
        assertEquals(Material.GLASS, MenuWindows.shown(builder).getItem(14).getType());

        MenuWindows.click(builder, 16, ClickType.RIGHT);
        assertEquals(WorldType.AMPLIFIED, gui.getCreator().type());
        assertEquals(Material.AMETHYST_CLUSTER, MenuWindows.shown(builder).getItem(16).getType());
        MenuWindows.click(builder, 16, ClickType.LEFT);
        MenuWindows.click(builder, 16, ClickType.LEFT);
        assertEquals(Material.MEDIUM_AMETHYST_BUD, MenuWindows.shown(builder).getItem(16).getType());
        MenuWindows.click(builder, 16, ClickType.LEFT);
        assertEquals(Material.LARGE_AMETHYST_BUD, MenuWindows.shown(builder).getItem(16).getType());
    }

    @Test
    @DisplayName("creating asks first, and a no creates nothing")
    void declined() {
        MenuWindows.click(builder, 44, ClickType.LEFT);
        assertEquals(45, MenuWindows.shown(builder).getSize(), "the confirmation");

        MenuWindows.click(builder, 16, ClickType.LEFT);

        assertNull(server.getWorld("fresh_world"));
    }
}
