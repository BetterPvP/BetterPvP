package me.mykindos.betterpvp.core.menu.listener;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.button.BackButton;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryType;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.sound.AudioExperience;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("The sounds of inventory menus")
class MenuSoundListenerTest {

    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        player = server.addPlayer();
        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        when(core.getName()).thenReturn("Core");
        Bukkit.getPluginManager().registerEvents(new MenuSoundListener(core), MockBukkit.createMockPlugin());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the lute opens the first menu, clicks from one to the next and back, and closes when the player leaves")
    void openClickClose() {
        final Row first = new Row();
        first.show(player);
        assertEquals(List.of("betterpvp:ui.menu.open"), heard());

        final Row second = new Row();
        second.setItem(0, new BackButton(first));
        second.show(player);
        assertEquals(List.of("betterpvp:ui.menu.click"), heard());

        MenuWindows.click(player, 0, ClickType.LEFT);
        assertEquals(List.of("betterpvp:ui.menu.click"), heard());

        player.closeInventory();
        assertEquals(List.of("betterpvp:ui.menu.close"), heard());

        first.show(player);
        assertEquals(List.of("betterpvp:ui.menu.open"), heard());
    }

    @Test
    @DisplayName("a chest makes none of them")
    void chest() {
        player.openInventory(Bukkit.createInventory(null, InventoryType.CHEST));
        player.closeInventory();

        assertEquals(List.of(), heard());
    }

    private List<String> heard() {
        server.getScheduler().performTicks(2);
        final List<String> sounds = player.getHeardSounds().stream().map(AudioExperience::getSound).toList();
        player.clearSounds();
        return sounds;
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
