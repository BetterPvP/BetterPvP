package me.mykindos.betterpvp.core.item.reforging;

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
import me.mykindos.betterpvp.core.item.component.impl.stat.ItemStat;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatAugmentation;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatAugmentationComponent;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatType;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBias;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;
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

@DisplayName("The reforge menu takes gold and an optional powder, and rerolls an item's stats")
class GuiReforgeTest {

    private static final StatType<Double> DAMAGE = StatType.builder(new NamespacedKey("test", "damage"), Double.class)
            .name("test.damage").build();
    private static final StatType<Double> SPEED = StatType.builder(new NamespacedKey("test", "speed"), Double.class)
            .name("test.speed").build();
    private static final int BUTTON = 15;

    private ServerMock server;
    private PlayerMock player;
    private MockedStatic<JavaPlugin> plugins;
    private ExtendedYamlConfiguration config;
    private StubItems items;
    private StatContainerComponent stats;
    private GuiReforge gui;
    private final List<PlayerReforgeItemEvent> reforges = new ArrayList<>();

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

        stats = new StatContainerComponent(List.of(new ItemStat<>(DAMAGE, 5.0, 4.0, 8.0)));
        items = new StubItems()
                .add(Material.IRON_SWORD, ItemRarity.RARE, stats, new PurityComponent(ItemPurity.PERFECT, true))
                .add(Material.GOLD_INGOT, ItemRarity.COMMON, new CurrencyComponent(1))
                .add(Material.GLOWSTONE_DUST, ItemRarity.COMMON, new StatAugmentationComponent(
                        List.of(new StatAugmentation(DAMAGE, 1, 1.0, StatAugmentation.Operation.ADD))))
                .add(Material.REDSTONE, ItemRarity.COMMON, new StatAugmentationComponent(
                        List.of(new StatAugmentation(SPEED, 1, 1.0, StatAugmentation.Operation.ADD))))
                .add(Material.FLINT, ItemRarity.RARE, new StatContainerComponent(List.of(new ItemStat<>(DAMAGE, 1.0))))
                .add(Material.APPLE, ItemRarity.COMMON);

        // The top of the purity's roll, so a reforge lands every stat on its range's maximum
        final PurityReforgeBias bias = mock(PurityReforgeBias.class);
        when(bias.generateBiasedRatio()).thenReturn(1.0);
        final PurityReforgeBiasRegistry biases = mock(PurityReforgeBiasRegistry.class);
        when(biases.getBias(any())).thenReturn(bias);

        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            void onReforge(PlayerReforgeItemEvent event) {
                reforges.add(event);
            }
        }, MockBukkit.createMockPlugin());

        gui = new GuiReforge(player, items.factory(), biases);
        gui.show(player);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an empty menu asks for an item on both buttons, and clicking does nothing")
    void anEmptyMenuShowsTheErrorButton() {
        assertEquals(error("no-item"), button(BUTTON));
        assertEquals(error("no-item"), button(16));

        MenuWindows.click(player, BUTTON, ClickType.LEFT);

        assertTrue(reforges.isEmpty());
    }

    @Test
    @DisplayName("a slot refuses an item of the wrong kind, and takes an item no factory knows")
    void slotsRefuseTheWrongKindOfItem() {
        assertFalse(inventory("goldInventory").setItem(null, 0, new ItemStack(Material.IRON_SWORD)));
        assertFalse(inventory("powderInventory").setItem(null, 0, new ItemStack(Material.GOLD_INGOT)));
        assertFalse(inventory("itemInventory").setItem(null, 0, new ItemStack(Material.APPLE)));

        assertTrue(inventory("itemInventory").setItem(null, 0, new ItemStack(Material.DIRT)));
        assertEquals(error("invalid-item"), button(BUTTON));
    }

    @Test
    @DisplayName("a reforge applies the powder, rerolls every stat, and takes the rarity's cost in gold and one powder")
    void aReforgeAppliesThePowderAndTakesTheCost() {
        put("goldInventory", Material.GOLD_INGOT, 5);
        put("powderInventory", Material.GLOWSTONE_DUST, 2);
        put("itemInventory", Material.IRON_SWORD, 1);
        assertEquals("core.menu.reforge.button.go.name", button(BUTTON));

        MenuWindows.click(player, BUTTON, ClickType.LEFT);

        assertEquals(1, reforges.size());
        final ItemStat<Double> damage = items.component(Material.IRON_SWORD, StatContainerComponent.class)
                .orElseThrow().getStat(DAMAGE).orElseThrow();
        assertEquals(5.0, damage.getRangeMin(), "The powder raises the bottom of the range by its value");
        assertEquals(8.0, damage.getValue(), "The reroll lands where the purity's bias puts it");
        assertEquals(2, inventory("goldInventory").getItem(0).getAmount(), "A rare item costs three gold bars");
        assertEquals(1, inventory("powderInventory").getItem(0).getAmount());
        assertEquals(Material.IRON_SWORD, inventory("itemInventory").getItem(0).getType());
    }

    @Test
    @DisplayName("without powder a reforge only rerolls, and the last powder and exact gold leave their slots empty")
    void aReforgeWithoutPowderOnlyRerolls() {
        config.set("items.reforging.costs.RARE", 2);
        put("goldInventory", Material.GOLD_INGOT, 2);
        put("itemInventory", Material.IRON_SWORD, 1);

        MenuWindows.click(player, BUTTON, ClickType.LEFT);

        final ItemStat<Double> damage = stats.getStat(DAMAGE).orElseThrow();
        assertEquals(4.0, damage.getRangeMin());
        assertEquals(8.0, damage.getValue());
        assertNull(inventory("goldInventory").getItem(0), "The configured cost used up all the gold");

        put("goldInventory", Material.GOLD_INGOT, 2);
        put("powderInventory", Material.GLOWSTONE_DUST, 1);
        MenuWindows.click(player, 16, ClickType.LEFT);

        assertNull(inventory("powderInventory").getItem(0));
        assertEquals(2, reforges.size());
    }

    @Test
    @DisplayName("too little gold, a stack of items or a powder for stats the item lacks blocks the reforge")
    void missingRequirementsBlockTheReforge() {
        put("goldInventory", Material.GOLD_INGOT, 2);
        put("itemInventory", Material.IRON_SWORD, 1);
        assertEquals(error("need-gold"), button(BUTTON), "Two gold bars don't pay for a rare item");

        put("goldInventory", Material.GOLD_INGOT, 3);
        put("powderInventory", Material.REDSTONE, 1);
        assertEquals(error("incompatible-stats"), button(BUTTON), "The powder only augments a stat the sword doesn't have");

        put("powderInventory", Material.GLOWSTONE_DUST, 1);
        put("itemInventory", Material.FLINT, 2);
        assertEquals(error("multiple-items"), button(BUTTON), "Only one item at a time");

        MenuWindows.click(player, BUTTON, ClickType.LEFT);
        assertTrue(reforges.isEmpty());
        assertEquals(3, inventory("goldInventory").getItem(0).getAmount());
    }

    @Test
    @DisplayName("a right click or a cancelled reforge event changes nothing")
    void aRightClickOrCancelledEventChangesNothing() {
        put("goldInventory", Material.GOLD_INGOT, 3);
        put("itemInventory", Material.IRON_SWORD, 1);

        MenuWindows.click(player, BUTTON, ClickType.RIGHT);
        assertTrue(reforges.isEmpty());

        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            void onReforge(PlayerReforgeItemEvent event) {
                event.setCancelled(true);
            }
        }, MockBukkit.createMockPlugin());
        MenuWindows.click(player, BUTTON, ClickType.LEFT);

        assertEquals(1, reforges.size());
        assertEquals(3, inventory("goldInventory").getItem(0).getAmount());
        assertEquals(5.0, stats.getStat(DAMAGE).orElseThrow().getValue());
    }

    @Test
    @DisplayName("closing the menu hands back the gold, powder and item")
    void closingRefundsEverything() {
        put("goldInventory", Material.GOLD_INGOT, 4);
        put("powderInventory", Material.GLOWSTONE_DUST, 1);
        put("itemInventory", Material.IRON_SWORD, 1);

        player.closeInventory();

        assertTrue(player.getInventory().contains(Material.GOLD_INGOT, 4));
        assertTrue(player.getInventory().contains(Material.GLOWSTONE_DUST, 1));
        assertTrue(player.getInventory().contains(Material.IRON_SWORD, 1));
    }

    private static String error(String key) {
        return "[✘] core.menu.reforge.error." + key;
    }

    private String button(int slot) {
        return ItemNames.in(gui, slot);
    }

    private void put(String inventory, Material material, int amount) {
        assertTrue(inventory(inventory).setItem(null, 0, new ItemStack(material, amount)));
    }

    private VirtualInventory inventory(String name) {
        try {
            final Field field = GuiReforge.class.getDeclaredField(name);
            field.setAccessible(true);
            return (VirtualInventory) field.get(gui);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
