package me.mykindos.betterpvp.core.settings.listeners;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.settings.menus.SettingCategory;
import me.mykindos.betterpvp.core.settings.menus.SettingsMenu;
import me.mykindos.betterpvp.core.settings.menus.buttons.EnumSettingsButton;
import me.mykindos.betterpvp.core.settings.menus.buttons.SettingsButton;
import me.mykindos.betterpvp.core.settings.menus.event.SettingsFetchEvent;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import lombok.NonNull;
import me.mykindos.betterpvp.core.inventory.window.Window;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * /settings lists one icon per category other features supply, and the general category flips each switch a player
 * clicks. Only players of YouTube rank and above get the tag switch, which cycles through its values.
 */
@DisplayName("The settings menus")
class SettingsMenusTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        // Changing a client's property announces it through Core, which isn't running here, so it's announced inline
        plugin = mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        player = server.addPlayer();
        server.getPluginManager().registerEvent(SettingsFetchEvent.class, mock(Listener.class), EventPriority.LOW,
                (listener, event) -> new SettingsListener().onMenuOpen((SettingsFetchEvent) event),
                MockBukkit.createMockPlugin());
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    private Client client(Rank rank) {
        final String uuid = player.getUniqueId().toString();
        return new Client(1, new Gamer(1, uuid), uuid, player.getName(), rank);
    }

    @Test
    @DisplayName("the menu shows one icon per supplied category, and clicking one opens it")
    void listsCategories() {
        final Client client = client(Rank.PLAYER);
        new SettingsMenu(player, client).show(player);

        final Inventory menu = MenuWindows.shown(player);
        assertEquals(9, menu.getSize());
        assertEquals(Material.REDSTONE_TORCH, menu.getItem(0).getType());
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, menu.getItem(1).getType());

        MenuWindows.click(player, 0, ClickType.LEFT);

        final Inventory general = MenuWindows.shown(player);
        assertEquals(18, general.getSize());
        assertEquals(Material.BARRIER, general.getItem(4).getType());
        assertEquals(List.of(Material.WRITABLE_BOOK, Material.WRITABLE_BOOK, Material.WRITABLE_BOOK, Material.JUKEBOX),
                List.of(general.getItem(9).getType(), general.getItem(10).getType(), general.getItem(11).getType(),
                        general.getItem(12).getType()));
        assertNull(general.getItem(13));
    }

    @Test
    @DisplayName("a category's own click action runs before the category opens")
    void categoryClickAction() {
        final List<String> clicked = new ArrayList<>();
        final Category category = new Category(clicked);
        server.getPluginManager().registerEvent(SettingsFetchEvent.class, mock(Listener.class), EventPriority.HIGH,
                (listener, event) -> ((SettingsFetchEvent) event).supply(category), MockBukkit.createMockPlugin());

        new SettingsMenu(player, client(Rank.PLAYER)).show(player);
        assertEquals(Material.COMPASS, MenuWindows.shown(player).getItem(1).getType());

        MenuWindows.click(player, 1, ClickType.LEFT);

        assertEquals(List.of("clicked", "shown"), clicked);
    }

    @Test
    @DisplayName("clicking a switch turns it on, and clicking it again later turns it off")
    void flipsSwitches() throws InterruptedException {
        final Client client = client(Rank.PLAYER);
        new SettingsMenu(player, client).show(player);
        MenuWindows.click(player, 0, ClickType.LEFT);

        MenuWindows.click(player, 9, ClickType.LEFT);
        MenuWindows.click(player, 12, ClickType.LEFT);

        assertEquals(Optional.of(true), client.getProperty(ClientProperty.TIPS_ENABLED));
        assertEquals(Optional.of(true), client.getProperty(ClientProperty.COOLDOWN_SOUNDS_ENABLED));
        assertTrue(client.getProperty(ClientProperty.CHAT_ENABLED).isEmpty());

        // Each switch ignores clicks for a fifth of a second after the last one
        Thread.sleep(250);
        MenuWindows.click(player, 9, ClickType.LEFT);

        assertEquals(Optional.of(false), client.getProperty(ClientProperty.TIPS_ENABLED));
    }

    @Test
    @DisplayName("the back button returns to the list of categories")
    void backReturns() {
        new SettingsMenu(player, client(Rank.PLAYER)).show(player);
        MenuWindows.click(player, 0, ClickType.LEFT);

        MenuWindows.click(player, 4, ClickType.LEFT);

        assertEquals(9, MenuWindows.shown(player).getSize());
    }

    @Test
    @DisplayName("a YouTube player also gets the tag switch, which steps from short to long to none and round")
    void tagSwitch() throws InterruptedException {
        final Client client = client(Rank.YOUTUBE);
        new SettingsMenu(player, client).show(player);
        MenuWindows.click(player, 0, ClickType.LEFT);
        assertEquals(Material.NAME_TAG, MenuWindows.shown(player).getItem(13).getType());

        final List<Object> tags = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            MenuWindows.click(player, 13, ClickType.LEFT);
            tags.add(client.getProperty(ClientProperty.SHOW_TAG).orElseThrow());
            Thread.sleep(250);
        }

        assertEquals(List.of("LONG", "NONE", "SHORT"), tags);
    }

    @Test
    @DisplayName("a tag switch with nothing chosen yet starts from its default and wraps from the last value")
    void tagButtonWraps() {
        final Client client = client(Rank.YOUTUBE);
        final Description icon = Description.builder()
                .icon(ItemView.builder().material(Material.NAME_TAG).build()).build();
        final EnumSettingsButton button = new EnumSettingsButton(client, ClientProperty.SHOW_TAG, Rank.ShowTag.LONG, icon);
        assertEquals("SHOW_TAG", button.getSetting());
        assertSame(icon, button.getDescription());
        assertEquals(0.2, button.getCooldown());

        button.handleClick(ClickType.LEFT, player, null);

        assertEquals(Optional.of("NONE"), client.getProperty(ClientProperty.SHOW_TAG));
    }

    @Test
    @DisplayName("an on/off switch offers to enable or disable in the player's language")
    void switchActionIsTranslated() {
        final Client client = client(Rank.PLAYER);
        final Description icon = Description.builder()
                .icon(ItemView.builder().material(Material.PAPER).build()).build();
        final SettingsButton button = new SettingsButton(client, ClientProperty.TIPS_ENABLED, icon);
        client.saveProperty(ClientProperty.TIPS_ENABLED, false);

        assertEquals(List.of("core.menu.settings.button.toggle.enable"), actionKeys(button));

        button.handleClick(ClickType.LEFT, player, null);

        assertEquals(List.of("core.menu.settings.button.toggle.disable"), actionKeys(button));
    }

    private static List<String> actionKeys(SettingsButton button) {
        return ((ItemView) button.getItemProvider()).getClickActions().values().stream()
                .map(action -> ((TranslatableComponent) action).key())
                .toList();
    }

    @Test
    @DisplayName("a player below YouTube rank has no tag switch, and closing the menu leaves no window")
    void noTagBelowYoutube() {
        new SettingsMenu(player, client(Rank.PLAYER)).show(player);
        MenuWindows.click(player, 0, ClickType.LEFT);
        assertFalse(MenuWindows.shown(player).getItem(13) != null
                && MenuWindows.shown(player).getItem(13).getType() == Material.NAME_TAG);

        player.closeInventory();

        assertEquals(InventoryType.CRAFTING, player.getOpenInventory().getType());
        assertThrows(IllegalStateException.class, () -> MenuWindows.shown(player));
    }

    /** A category that records being clicked and shown, in order. */
    private static final class Category extends AbstractGui implements SettingCategory {

        private final List<String> clicked;

        private Category(List<String> clicked) {
            super(9, 1);
            this.clicked = clicked;
        }

        @Override
        public Component getTitle() {
            return Component.text("Category");
        }

        @Override
        public Description getDescription() {
            return Description.builder()
                    .icon(ItemView.builder().material(Material.COMPASS).build())
                    .clickFunction(click -> clicked.add("clicked"))
                    .build();
        }

        @Override
        public Window show(@NonNull Player player) {
            clicked.add("shown");
            return null;
        }
    }
}
