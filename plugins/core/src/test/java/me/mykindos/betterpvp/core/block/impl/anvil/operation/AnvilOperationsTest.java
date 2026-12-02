package me.mykindos.betterpvp.core.block.impl.anvil.operation;

import me.mykindos.betterpvp.core.anvil.AnvilRecipe;
import me.mykindos.betterpvp.core.anvil.AnvilRecipeRegistry;
import me.mykindos.betterpvp.core.anvil.AnvilRecipeResult;
import me.mykindos.betterpvp.core.block.impl.anvil.AnvilItemManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.durability.DurabilityComponent;
import me.mykindos.betterpvp.core.item.component.impl.repair.RepairableComponent;
import me.mykindos.betterpvp.core.repair.RepairPlan;
import me.mykindos.betterpvp.core.repair.RepairService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The anvil picks a craft or a repair and carries it out")
class AnvilOperationsTest {

    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final AnvilRecipeRegistry recipes = mock(AnvilRecipeRegistry.class);
    private final RepairService repairs = mock(RepairService.class);
    private final ClientManager clients = mock(ClientManager.class);
    private final AnvilOperationResolver resolver = new AnvilOperationResolver(recipes, itemFactory, clients, repairs);
    private final World world = mock(World.class);
    private final Location location = new Location(world, 0, 64, 0);
    private final Player player = mock(Player.class);

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a matching recipe is a craft, otherwise a repair the items allow, otherwise nothing")
    void aRecipeComesBeforeARepair() {
        final AnvilRecipe recipe = mock(AnvilRecipe.class);
        when(recipes.findRecipe(anyMap())).thenReturn(Optional.of(recipe));
        assertInstanceOf(CraftOperation.class, resolver.resolve(Map.of(), Map.of()).orElseThrow());

        when(recipes.findRecipe(anyMap())).thenReturn(Optional.empty());
        final RepairPlan ready = plan(RepairPlan.Status.READY, 6);
        when(repairs.resolve(anyMap())).thenReturn(Optional.of(ready));
        assertInstanceOf(RepairOperation.class, resolver.resolve(Map.of(), Map.of()).orElseThrow());

        when(repairs.resolve(anyMap())).thenReturn(Optional.empty());
        assertTrue(resolver.resolve(Map.of(), Map.of()).isEmpty());
    }

    @Test
    @DisplayName("a repair restores the item, takes the planned reinforcements and leaves everything else")
    void aRepairRestoresAndConsumes() {
        final DurabilityComponent durability = new DurabilityComponent(100);
        durability.setDamage(40);
        final RepairableComponent repairable = new RepairableComponent();
        final ItemInstance sword = item(stack(Material.IRON_SWORD, 1));
        when(sword.getComponent(DurabilityComponent.class)).thenReturn(Optional.of(durability));
        when(sword.getComponent(RepairableComponent.class)).thenReturn(Optional.of(repairable));
        final ItemInstance partial = item(stack(Material.IRON_INGOT, 5));
        final ItemInstance whole = item(stack(Material.IRON_INGOT, 2));
        final ItemInstance stick = item(stack(Material.STICK, 1));
        final RepairPlan plan = new RepairPlan(sword, durability, repairable, ItemRarity.RARE, 25, true,
                RepairPlan.Status.READY, 3, 4, List.of(new RepairPlan.ReinforcementConsumption(partial, 2),
                new RepairPlan.ReinforcementConsumption(whole, 2)));
        final Map<Integer, ItemInstance> anvil = new HashMap<>(Map.of(0, sword, 1, partial, 2, whole, 3, stick));
        anvil.put(4, null);

        final List<ItemInstance> left = new RepairOperation(plan, itemFactory).complete(player, anvil, location);

        assertEquals(15, durability.getDamage());
        assertEquals(25, repairable.getRestoredLifetime());
        verify(sword).serializeAllComponentsToItemStack();
        assertEquals(3, left.size());
        assertTrue(left.containsAll(List.of(sword, partial, stick)));
        assertEquals(3, partial.createItemStack().getAmount());
    }

    @Test
    @DisplayName("a repair restores no more than the damage, and a plan that can't repair changes nothing")
    void repairsAreClampedAndRefused() {
        final DurabilityComponent durability = new DurabilityComponent(100);
        durability.setDamage(10);
        final RepairableComponent repairable = new RepairableComponent();
        final ItemInstance sword = item(stack(Material.IRON_SWORD, 1));
        when(sword.getComponent(DurabilityComponent.class)).thenReturn(Optional.of(durability));
        when(sword.getComponent(RepairableComponent.class)).thenReturn(Optional.of(repairable));
        final RepairPlan ready = new RepairPlan(sword, durability, repairable, ItemRarity.RARE, 25, true,
                RepairPlan.Status.READY, 3, 1, List.of());
        new RepairOperation(ready, itemFactory).complete(player, new HashMap<>(Map.of(0, sword)), location);
        assertEquals(0, durability.getDamage());
        assertEquals(10, repairable.getRestoredLifetime());

        final ItemInstance other = item(stack(Material.STICK, 1));
        final RepairPlan refused = new RepairPlan(sword, durability, repairable, ItemRarity.RARE, 0, false,
                RepairPlan.Status.EXHAUSTED, 3, 6, List.of());
        final List<ItemInstance> left = new RepairOperation(refused, itemFactory)
                .complete(player, new HashMap<>(Map.of(0, sword, 1, other)), location);
        assertEquals(2, left.size());
        verify(sword, times(1)).serializeAllComponentsToItemStack();
    }

    @Test
    @DisplayName("the repair hologram shows the cost, the swings left, or that the item is spent")
    void theRepairHologram() {
        final RepairOperation ready = new RepairOperation(plan(RepairPlan.Status.READY, 6), itemFactory);
        assertEquals(3, ready.requiredSwings());
        assertEquals("6x " + ItemRarity.RARE.getName() + " Reinforcements\n2x Hammer Swings", plain(ready.hologramText(1)));
        assertEquals("", plain(ready.hologramText(3)));

        final RepairOperation single = new RepairOperation(plan(RepairPlan.Status.INSUFFICIENT_CATALYST, 1), itemFactory);
        assertEquals("1x " + ItemRarity.RARE.getName() + " Reinforcement", plain(single.hologramText(0)));

        final String exhausted = plain(new RepairOperation(plan(RepairPlan.Status.EXHAUSTED, 6), itemFactory)
                .hologramText(0));
        assertTrue(exhausted.startsWith("Not Repairable\n"), exhausted);
    }

    @Test
    @DisplayName("a craft consumes the ingredients, drops its results and counts them for the player")
    void aCraftDropsItsResults() {
        final AnvilRecipe recipe = mock(AnvilRecipe.class);
        final BaseItem scrap = mock(BaseItem.class);
        final ItemStack bladeStack = stack(Material.IRON_SWORD, 1);
        final ItemInstance blade = item(bladeStack);
        final ItemStack scrapStack = stack(Material.IRON_NUGGET, 1);
        final ItemInstance scrapItem = item(scrapStack);
        when(itemFactory.create(scrap)).thenReturn(scrapItem);
        when(recipe.createResult()).thenReturn(new AnvilRecipeResult(blade,
                List.of(scrap)));
        when(recipe.getRequiredHammerSwings()).thenReturn(4);
        final ItemInstance leftover = item(stack(Material.IRON_INGOT, 1));
        doAnswer(invocation -> {
            final Map<Integer, ItemInstance> items = invocation.getArgument(0);
            items.remove(0);
            return List.of(0);
        }).when(recipe).consumeIngredients(anyMap(), any());
        final Map<Integer, ItemInstance> anvil = new HashMap<>(Map.of(0, item(stack(Material.IRON_INGOT, 1)),
                1, leftover));

        final CraftOperation craft = new CraftOperation(recipe, itemFactory, clients);
        final List<ItemInstance> left = craft.complete(player, anvil, location);

        assertEquals(List.of(leftover), left);
        verify(world).dropItemNaturally(location, bladeStack);
        verify(world).dropItemNaturally(location, scrapStack);
        verify(clients, times(2)).incrementStat(eq(player), any(IStat.class), anyLong());
        assertEquals(4, craft.requiredSwings());
        assertEquals("3", plain(craft.hologramText(1)));
        assertEquals("", plain(craft.hologramText(4)));
    }

    @Test
    @DisplayName("the anvil holds up to ten items, and works out its operation each time they change")
    void theAnvilHoldsTenItems() {
        when(recipes.findRecipe(anyMap())).thenReturn(Optional.empty());
        when(repairs.resolve(anyMap())).thenReturn(Optional.empty());
        final AnvilItemManager anvil = new AnvilItemManager(resolver);
        assertNull(anvil.removeLastItem());
        assertFalse(anvil.hasItems());

        final List<ItemInstance> placed = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            final ItemInstance item = item(stack(Material.IRON_INGOT, 1));
            placed.add(item);
            assertTrue(anvil.addItem(item));
        }
        assertTrue(anvil.isFull());
        final ItemInstance oneTooMany = item(stack(Material.STICK, 1));
        assertFalse(anvil.addItem(oneTooMany));
        assertFalse(anvil.hasOperation());

        final RepairPlan ready = plan(RepairPlan.Status.READY, 6);
        when(repairs.resolve(anyMap())).thenReturn(Optional.of(ready));
        assertSame(placed.getLast(), anvil.removeLastItem());
        assertTrue(anvil.hasOperation());
        assertEquals(9, anvil.getItemCount());
        assertEquals(9, anvil.getItemsAsMap().size());

        anvil.updateItemsAfterRecipe(List.of());
        assertFalse(anvil.hasOperation());
        assertTrue(anvil.getItems().isEmpty());
    }

    private RepairPlan plan(RepairPlan.Status status, int reinforcements) {
        final ItemInstance sword = item(stack(Material.IRON_SWORD, 1));
        return new RepairPlan(sword, new DurabilityComponent(100), new RepairableComponent(), ItemRarity.RARE, 10,
                status == RepairPlan.Status.READY, status, 3, reinforcements, List.of());
    }

    private ItemInstance item(ItemStack stack) {
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.createItemStack()).thenReturn(stack);
        when(itemFactory.fromItemStack(stack)).thenReturn(Optional.of(instance));
        return instance;
    }

    private static ItemStack stack(Material material, int amount) {
        final ItemStack stack = mock(ItemStack.class);
        final int[] current = {amount};
        when(stack.getType()).thenReturn(material);
        when(stack.getAmount()).thenAnswer(invocation -> current[0]);
        doAnswer(invocation -> current[0] = invocation.getArgument(0)).when(stack).setAmount(anyInt());
        return stack;
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
