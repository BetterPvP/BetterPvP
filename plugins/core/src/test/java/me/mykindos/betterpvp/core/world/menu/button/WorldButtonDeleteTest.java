package me.mykindos.betterpvp.core.world.menu.button;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.chat.ChatCallbacks;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.world.WorldHandler;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import net.kyori.adventure.text.Component;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Shift right clicking a world asks first, and deletes it only on yes. */
@DisplayName("Deleting a world from its button")
class WorldButtonDeleteTest {

    private final WorldHandler handler = mock(WorldHandler.class);
    private ServerMock server;
    private PlayerMock admin;
    private BPvPWorld world;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        admin = server.addPlayer();
        // Unloaded, as drawing a loaded world's button reads force-loaded chunks, which MockBukkit doesn't have
        world = new BPvPWorld("arena");
        new Manager(new WorldButton(mock(Core.class), world, mock(ChatCallbacks.class), handler)).show(admin);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("yes deletes the world and closes the question")
    void yesDeletes() {
        MenuWindows.click(admin, 0, ClickType.SHIFT_RIGHT);
        assertEquals(45, MenuWindows.shown(admin).getSize());

        MenuWindows.click(admin, 10, ClickType.LEFT);

        verify(handler).deleteWorld(world);
        assertEquals(InventoryType.CRAFTING, admin.getOpenInventory().getType());
    }

    @Test
    @DisplayName("no keeps the world")
    void noKeeps() {
        MenuWindows.click(admin, 0, ClickType.SHIFT_RIGHT);

        MenuWindows.click(admin, 16, ClickType.LEFT);

        verify(handler, never()).deleteWorld(any());
        assertEquals(InventoryType.CRAFTING, admin.getOpenInventory().getType());
    }

    /** A one-row menu holding just the button. */
    private static final class Manager extends AbstractGui implements Windowed {

        private Manager(WorldButton button) {
            super(9, 1);
            setItem(0, button);
        }

        @Override
        public Component getTitle() {
            return Component.text("Worlds");
        }
    }
}
