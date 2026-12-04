package me.mykindos.betterpvp.core.item.command;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.StubItems;
import me.mykindos.betterpvp.core.item.component.impl.purity.ItemPurity;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@DisplayName("/attune sockets <n> attunes an item with an exact number of rune sockets")
class AttunementCommandTest {

    private static final NamespacedKey OLD_RUNE = new NamespacedKey("old", "rune");

    private ServerMock server;
    private PlayerMock player;
    private MockedStatic<JavaPlugin> plugins;
    private StubItems items;
    private Socketable augment;
    private AttunementCommand command;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        player = server.addPlayer();

        augment = mock(Socketable.class);
        items = new StubItems()
                // An unattuned sword with one augment and one unknown rune in its only socket pair
                .add(Material.IRON_SWORD, ItemRarity.EPIC, new PurityComponent(ItemPurity.PITIFUL),
                        new SocketableContainerComponent(2, 2, List.of(augment), List.of(OLD_RUNE)))
                .add(Material.IRON_AXE, ItemRarity.RARE, new PurityComponent(ItemPurity.MODERATE),
                        new SocketableContainerComponent(1, 3))
                .add(Material.IRON_HOE, ItemRarity.COMMON, new PurityComponent(ItemPurity.FRAGILE))
                .add(Material.STICK, ItemRarity.COMMON);

        command = new AttunementCommand(items.factory(), mock(RuneSlotDistributionRegistry.class));
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("it attunes the held item and sets its sockets, keeping the runes and augments already socketed")
    void setsSocketsAndKeepsRunes() {
        hold(Material.IRON_SWORD);

        command.execute(player, client(), "sockets", "3");

        assertEquals("core.command.attune.sockets.success", key(player.nextComponentMessage()));
        assertTrue(purity(Material.IRON_SWORD).isAttuned());
        final SocketableContainerComponent sockets = sockets(Material.IRON_SWORD);
        assertEquals(3, sockets.getSockets());
        assertEquals(3, sockets.getMaxSockets());
        assertEquals(List.of(augment), sockets.getSocketables());
        assertEquals(List.of(OLD_RUNE), sockets.getUnknownRunes());
        assertEquals(Material.IRON_SWORD, player.getInventory().getItemInMainHand().getType());
    }

    @Test
    @DisplayName("it can lower the sockets of an empty item, and keeps the item's higher upgrade cap")
    void lowersSocketsAndKeepsTheCap() {
        hold(Material.IRON_AXE);

        command.execute(player, client(), "sockets", "0");

        final SocketableContainerComponent sockets = sockets(Material.IRON_AXE);
        assertEquals(0, sockets.getSockets());
        assertEquals(3, sockets.getMaxSockets());
        assertTrue(purity(Material.IRON_AXE).isAttuned());
    }

    @Test
    @DisplayName("a count above the most any item can hold is clamped, with a message saying so")
    void clampsToTheMaximum() {
        hold(Material.IRON_AXE);

        command.execute(player, client(), "sockets", "9");

        assertEquals("core.command.attune.sockets.clamped", key(player.nextComponentMessage()));
        assertEquals("core.command.attune.sockets.success", key(player.nextComponentMessage()));
        assertEquals(4, sockets(Material.IRON_AXE).getSockets());
        assertEquals(4, sockets(Material.IRON_AXE).getMaxSockets());
    }

    @Test
    @DisplayName("fewer sockets than the item has filled is refused and changes nothing")
    void refusesFewerSocketsThanAreFilled() {
        hold(Material.IRON_SWORD);

        command.execute(player, client(), "sockets", "1");

        assertEquals("core.command.attune.sockets.too_few", key(player.nextComponentMessage()));
        assertFalse(purity(Material.IRON_SWORD).isAttuned());
        assertEquals(2, sockets(Material.IRON_SWORD).getSockets());
    }

    @Test
    @DisplayName("a missing or bad count, an item without sockets and an item without purity are each refused")
    void refusesBadInput() {
        hold(Material.IRON_AXE);
        command.execute(player, client(), "sockets");
        assertEquals("core.command.attune.sockets.usage", key(player.nextComponentMessage()));
        command.execute(player, client(), "sockets", "lots");
        assertEquals("core.command.attune.sockets.usage", key(player.nextComponentMessage()));
        command.execute(player, client(), "sockets", "-1");
        assertEquals("core.command.attune.sockets.usage", key(player.nextComponentMessage()));
        assertFalse(purity(Material.IRON_AXE).isAttuned());

        hold(Material.IRON_HOE);
        command.execute(player, client(), "sockets", "2");
        assertEquals("core.command.attune.sockets.no_sockets", key(player.nextComponentMessage()));
        assertFalse(purity(Material.IRON_HOE).isAttuned());

        hold(Material.STICK);
        command.execute(player, client(), "sockets", "2");
        assertEquals("core.command.attune.no_purity", key(player.nextComponentMessage()));
    }

    @Test
    @DisplayName("with --all it sets the sockets of every socketable item it can, skipping the rest")
    void setsSocketsOfTheWholeInventory() {
        player.getInventory().setItem(0, new ItemStack(Material.IRON_SWORD));
        player.getInventory().setItem(1, new ItemStack(Material.IRON_AXE));
        player.getInventory().setItem(2, new ItemStack(Material.IRON_HOE));

        command.execute(player, client(), "sockets", "1", "--all");

        assertEquals("core.command.attune.processed", key(player.nextComponentMessage()));
        assertNull(player.nextComponentMessage(), "Items that are skipped don't each send a message");
        assertEquals(2, sockets(Material.IRON_SWORD).getSockets(), "The sword's two filled sockets are kept");
        assertFalse(purity(Material.IRON_SWORD).isAttuned());
        assertEquals(1, sockets(Material.IRON_AXE).getSockets());
        assertTrue(purity(Material.IRON_AXE).isAttuned());
        assertFalse(purity(Material.IRON_HOE).isAttuned());
    }

    @Test
    @DisplayName("it tab-completes its subcommands, socket counts and flags")
    void tabCompletes() {
        assertEquals(List.of("set", "toggle", "sockets"), command.processTabComplete(player, new String[]{""}));
        assertEquals(List.of("set", "sockets"), command.processTabComplete(player, new String[]{"s"}));
        assertEquals(List.of("0", "1", "2", "3", "4"),
                command.processTabComplete(player, new String[]{"sockets", ""}));
        assertEquals(List.of("true", "false"), command.processTabComplete(player, new String[]{"set", ""}));
        assertEquals(List.of("--all"), command.processTabComplete(player, new String[]{"sockets", "2", ""}));
        assertEquals(List.of("--all"), command.processTabComplete(player, new String[]{"toggle", ""}));
    }

    private void hold(Material material) {
        player.getInventory().setItemInMainHand(new ItemStack(material));
    }

    private PurityComponent purity(Material material) {
        return items.component(material, PurityComponent.class).orElseThrow();
    }

    private SocketableContainerComponent sockets(Material material) {
        return items.component(material, SocketableContainerComponent.class).orElseThrow();
    }

    private Client client() {
        return mock(Client.class);
    }

    private static String key(Component component) {
        if (component == null) {
            return null;
        }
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
