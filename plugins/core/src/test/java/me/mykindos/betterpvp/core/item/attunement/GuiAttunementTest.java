package me.mykindos.betterpvp.core.item.attunement;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.inventory.inventory.VirtualInventory;
import me.mykindos.betterpvp.core.item.ItemNames;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.StubItems;
import me.mykindos.betterpvp.core.item.component.impl.currency.CurrencyComponent;
import me.mykindos.betterpvp.core.item.component.impl.purity.ItemPurity;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.impl.AttunementStone;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistribution;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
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

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("The attunement menu takes gold and a stone, attunes an item and rolls its rune sockets")
class GuiAttunementTest {

    private static final int BUTTON = 15;

    private ServerMock server;
    private PlayerMock player;
    private MockedStatic<JavaPlugin> plugins;
    private ExtendedYamlConfiguration config;
    private StubItems items;
    private RuneSlotDistribution distribution;
    private GuiAttunement gui;
    private final List<PlayerAttuneItemEvent> attunements = new ArrayList<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        player = server.addPlayer();
        config = new ExtendedYamlConfiguration();
        final Core core = mock(Core.class);
        when(core.getConfig()).thenReturn(config);
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);

        items = new StubItems()
                .add(Material.IRON_SWORD, ItemRarity.EPIC, new PurityComponent(ItemPurity.POLISHED),
                        new SocketableContainerComponent(1, 1, List.of(), List.of(new NamespacedKey("old", "rune"))))
                .add(Material.IRON_AXE, ItemRarity.UNCOMMON, new PurityComponent(ItemPurity.PITIFUL, true))
                .add(Material.IRON_HOE, ItemRarity.COMMON, new PurityComponent(ItemPurity.FRAGILE))
                .add(Material.FLINT, ItemRarity.COMMON, new PurityComponent(ItemPurity.FRAGILE))
                .add(Material.STICK, ItemRarity.COMMON)
                .add(Material.GOLD_INGOT, ItemRarity.COMMON, new CurrencyComponent(1))
                .add(Material.AMETHYST_SHARD, ItemRarity.RARE, mock(AttunementStone.class));

        distribution = mock(RuneSlotDistribution.class);
        when(distribution.roll()).thenReturn(new RuneSlotDistribution.RuneSlotRoll(0, 2));
        final RuneSlotDistributionRegistry distributions = mock(RuneSlotDistributionRegistry.class);
        when(distributions.getDistribution(any())).thenReturn(distribution);

        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            void onAttune(PlayerAttuneItemEvent event) {
                attunements.add(event);
            }
        }, MockBukkit.createMockPlugin());

        gui = new GuiAttunement(player, items.factory(), distributions);
        gui.show(player);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an empty menu asks for an item on both buttons, and slots refuse the wrong kind of item")
    void anEmptyMenuAsksForAnItem() {
        assertEquals(error("no-item"), ItemNames.in(gui, BUTTON));
        assertEquals(error("no-item"), ItemNames.in(gui, 16));

        assertFalse(inventory("goldInventory").setItem(null, 0, new ItemStack(Material.AMETHYST_SHARD)));
        assertFalse(inventory("stoneInventory").setItem(null, 0, new ItemStack(Material.GOLD_INGOT)));
        assertFalse(inventory("itemInventory").setItem(null, 0, new ItemStack(Material.STICK)));
        assertTrue(inventory("itemInventory").setItem(null, 0, new ItemStack(Material.DIRT)));
        assertEquals(error("invalid-item"), ItemNames.in(gui, BUTTON));

        MenuWindows.click(player, BUTTON, ClickType.LEFT);
        assertTrue(attunements.isEmpty());
    }

    @Test
    @DisplayName("an attuned item, a stack, a missing stone or too little gold each block attunement")
    void missingRequirementsBlockAttunement() {
        put("itemInventory", Material.IRON_SWORD, 1);
        assertEquals(error("need-stone"), ItemNames.in(gui, BUTTON));

        put("stoneInventory", Material.AMETHYST_SHARD, 1);
        assertEquals(error("need-gold"), ItemNames.in(gui, BUTTON));

        put("goldInventory", Material.GOLD_INGOT, 4);
        assertEquals(error("need-gold"), ItemNames.in(gui, BUTTON), "An epic item costs five gold bars");

        put("itemInventory", Material.IRON_AXE, 1);
        assertEquals(error("already-attuned"), ItemNames.in(gui, BUTTON));

        put("itemInventory", Material.FLINT, 2);
        assertEquals(error("multiple-items"), ItemNames.in(gui, BUTTON));

        MenuWindows.click(player, BUTTON, ClickType.LEFT);
        assertTrue(attunements.isEmpty());
        assertEquals(4, inventory("goldInventory").getItem(0).getAmount());
    }

    @Test
    @DisplayName("attuning marks the item attuned, rolls sockets without dropping its runes, and takes gold and a stone")
    void attuningRollsSocketsAndTakesTheCost() {
        put("itemInventory", Material.IRON_SWORD, 1);
        put("stoneInventory", Material.AMETHYST_SHARD, 2);
        put("goldInventory", Material.GOLD_INGOT, 7);
        assertEquals("core.menu.attunement.button.go.name", ItemNames.in(gui, BUTTON));

        MenuWindows.click(player, BUTTON, ClickType.LEFT);

        assertEquals(1, attunements.size());
        assertTrue(items.component(Material.IRON_SWORD, PurityComponent.class).orElseThrow().isAttuned());
        final SocketableContainerComponent sockets = items.component(Material.IRON_SWORD,
                SocketableContainerComponent.class).orElseThrow();
        assertEquals(1, sockets.getSockets(), "A roll of no sockets still leaves room for the rune already there");
        assertEquals(2, sockets.getMaxSockets());
        assertEquals(List.of(new NamespacedKey("old", "rune")), sockets.getUnknownRunes());
        assertEquals(2, inventory("goldInventory").getItem(0).getAmount());
        assertEquals(1, inventory("stoneInventory").getItem(0).getAmount());
        assertEquals(error("already-attuned"), ItemNames.in(gui, BUTTON));
    }

    @Test
    @DisplayName("an item without sockets is only attuned, and the configured cost can use up the gold and last stone")
    void anItemWithoutSocketsIsOnlyAttuned() {
        config.set("items.attunement.costs.COMMON", 3);
        put("itemInventory", Material.IRON_HOE, 1);
        put("stoneInventory", Material.AMETHYST_SHARD, 1);
        put("goldInventory", Material.GOLD_INGOT, 3);

        MenuWindows.click(player, 16, ClickType.LEFT);

        assertTrue(items.component(Material.IRON_HOE, PurityComponent.class).orElseThrow().isAttuned());
        assertTrue(items.component(Material.IRON_HOE, SocketableContainerComponent.class).isEmpty());
        assertNull(inventory("goldInventory").getItem(0));
        assertNull(inventory("stoneInventory").getItem(0));
    }

    @Test
    @DisplayName("a right click or a cancelled attunement event changes nothing, and closing hands everything back")
    void aRightClickOrCancelledEventChangesNothing() {
        put("itemInventory", Material.IRON_HOE, 1);
        put("stoneInventory", Material.AMETHYST_SHARD, 1);
        put("goldInventory", Material.GOLD_INGOT, 2);

        MenuWindows.click(player, BUTTON, ClickType.RIGHT);
        assertTrue(attunements.isEmpty());

        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            void onAttune(PlayerAttuneItemEvent event) {
                event.setCancelled(true);
            }
        }, MockBukkit.createMockPlugin());
        MenuWindows.click(player, BUTTON, ClickType.LEFT);

        assertEquals(1, attunements.size());
        assertFalse(items.component(Material.IRON_HOE, PurityComponent.class).orElseThrow().isAttuned());

        player.closeInventory();

        assertTrue(player.getInventory().contains(Material.IRON_HOE, 1));
        assertTrue(player.getInventory().contains(Material.AMETHYST_SHARD, 1));
        assertTrue(player.getInventory().contains(Material.GOLD_INGOT, 2));
    }

    private static String error(String key) {
        return "[✘] core.menu.attunement.error." + key;
    }

    private void put(String inventory, Material material, int amount) {
        assertTrue(inventory(inventory).setItem(null, 0, new ItemStack(material, amount)));
    }

    private VirtualInventory inventory(String name) {
        try {
            final Field field = GuiAttunement.class.getDeclaredField(name);
            field.setAccessible(true);
            return (VirtualInventory) field.get(gui);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
