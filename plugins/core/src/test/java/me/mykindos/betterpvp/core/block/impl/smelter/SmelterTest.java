package me.mykindos.betterpvp.core.block.impl.smelter;

import me.mykindos.betterpvp.core.block.SmartBlockInstance;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.metal.casting.CastingMold;
import me.mykindos.betterpvp.core.metal.casting.CastingMoldRecipe;
import me.mykindos.betterpvp.core.metal.casting.CastingMoldRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.smelting.Alloy;
import me.mykindos.betterpvp.core.recipe.smelting.LiquidAlloy;
import me.mykindos.betterpvp.core.recipe.smelting.SmeltingRecipe;
import me.mykindos.betterpvp.core.recipe.smelting.SmeltingRecipeBuilder;
import me.mykindos.betterpvp.core.recipe.smelting.SmeltingService;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("The smelter burns fuel, melts ores into liquid and casts it into molds")
class SmelterTest {

    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final Alloy steel = alloy("Steel", 500f);
    private final Alloy bronze = alloy("Bronze", 300f);
    private Location location;

    @BeforeEach
    void setUp() {
        final World world = MockBukkit.mock().addSimpleWorld("forge");
        location = new Location(world, 0, 64, 0);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("without fuel nothing lights, a fire burns down 50 ms a tick, and a dead fire cools a degree a tick")
    void theFireBurnsDownAndCools() {
        final SmelterFuelManager fuel = new SmelterFuelManager(itemFactory, 60_000);
        assertFalse(fuel.tryConsumeFuel(location));
        assertFalse(fuel.isBurning());

        fuel.setBurnTime(100);
        fuel.setTemperature(10);
        fuel.updatePerTick();
        assertEquals(50, fuel.getBurnTime());
        assertEquals(10f, fuel.getTemperature());
        fuel.updatePerTick();
        assertFalse(fuel.isBurning());

        fuel.updatePerTick();
        assertEquals(9f, fuel.getTemperature());
        assertTrue(fuel.hasHeat());
        fuel.setTemperature(0.5f);
        fuel.updatePerTick();
        assertFalse(fuel.hasHeat());
    }

    @Test
    @DisplayName("the liquid tank holds one alloy up to its capacity")
    void theTankHoldsOneAlloy() {
        final SmelterLiquidManager tank = new SmelterLiquidManager(1_000);

        assertTrue(tank.addLiquid(new LiquidAlloy(steel, 600)));
        assertFalse(tank.addLiquid(new LiquidAlloy(bronze, 10)));
        assertFalse(tank.addLiquid(new LiquidAlloy(steel, 500)));
        assertTrue(tank.addLiquid(new LiquidAlloy(steel, 400)));
        assertEquals(0, tank.getRemainingLiquidCapacity());

        assertFalse(tank.consumeLiquid(2_000));
        assertTrue(tank.consumeLiquid(250));
        assertEquals(750, tank.getCurrentLiquidAmount());
        assertTrue(tank.hasLiquid(750));
        assertTrue(tank.consumeLiquid(750));
        assertFalse(tank.hasLiquid());
        assertNull(tank.getStoredLiquid());

        tank.setStoredLiquid(new LiquidAlloy(bronze, 5));
        tank.clearLiquid();
        assertTrue(tank.isCompatibleWith(new LiquidAlloy(steel, 1)));
    }

    @Test
    @DisplayName("ore melts only with a recipe, a lit fire hot enough, and room in the tank, after four seconds")
    void oreMeltsAfterFourSeconds() {
        final BaseItem iron = mock(BaseItem.class);
        final SmeltingRecipe recipe = SmeltingRecipeBuilder.create().addIngredient(iron, 1).setPrimaryResult(steel, 100)
                .build(itemFactory);
        final SmeltingService smelting = mock(SmeltingService.class);
        when(smelting.findMatchingRecipe(anyMap())).thenReturn(Optional.of(recipe));
        when(smelting.executeRecipe(any(), anyMap())).thenReturn(recipe.createResult());
        final SmelterProcessingEngine engine = new SmelterProcessingEngine(smelting, itemFactory,
                mock(CastingMoldRecipeRegistry.class));
        final ItemInstance ore = item(stack(Material.RAW_IRON, 1));
        engine.getContentItems().setContent(List.of(ore));
        final SmelterLiquidManager tank = new SmelterLiquidManager(1_000);
        final SmelterFuelManager fire = new SmelterFuelManager(itemFactory, 60_000);

        assertTrue(engine.matchRecipe());
        assertFalse(engine.processSmelting(tank, fire));

        fire.setBurnTime(10_000);
        fire.setTemperature(100);
        assertFalse(engine.processSmelting(tank, fire));

        fire.setTemperature(600);
        int ticks = 0;
        while (!tank.hasLiquid() && ticks < 200) {
            engine.processSmelting(tank, fire);
            ticks++;
        }
        assertTrue(ticks >= 80 && ticks <= 83, "melted after " + ticks + " ticks");
        assertEquals(100, tank.getCurrentLiquidAmount());
        assertEquals(0f, engine.getSmeltingProgress());

        final SmelterLiquidManager bronzeTank = new SmelterLiquidManager(1_000);
        bronzeTank.addLiquid(new LiquidAlloy(bronze, 10));
        assertFalse(engine.processSmelting(bronzeTank, fire));

        when(smelting.findMatchingRecipe(anyMap())).thenReturn(Optional.empty());
        assertFalse(engine.matchRecipe());
        assertNull(engine.getSmeltingAlloy());
    }

    @Test
    @DisplayName("casting needs liquid, a mold and a recipe for both, takes the mold's share and waits two seconds")
    void castingFillsTheMold() {
        final CastingMoldRecipeRegistry molds = mock(CastingMoldRecipeRegistry.class);
        final SmelterProcessingEngine engine = new SmelterProcessingEngine(mock(SmeltingService.class), itemFactory,
                molds);
        final SmelterLiquidManager tank = new SmelterLiquidManager(1_000);
        final SmartBlockInstance block = mock(SmartBlockInstance.class);
        when(block.getLocation()).thenReturn(location);
        final CastingMold ingotMold = mock(CastingMold.class);
        final BaseItem ingot = mock(BaseItem.class);
        final ItemInstance cast = item(stack(Material.IRON_INGOT, 1));
        when(itemFactory.create(ingot)).thenReturn(cast);
        final CastingMoldRecipe recipe = new CastingMoldRecipe(ingotMold, 300, steel, ingot, itemFactory);

        assertFalse(engine.tryFillCastingMold(tank, block));
        tank.addLiquid(new LiquidAlloy(steel, 500));
        assertFalse(engine.tryFillCastingMold(tank, block));
        engine.setCastingMold(ingotMold);
        when(molds.findRecipeForAlloy(ingotMold, steel)).thenReturn(Optional.empty());
        assertFalse(engine.tryFillCastingMold(tank, block));

        when(molds.findRecipeForAlloy(ingotMold, steel)).thenReturn(Optional.of(recipe));
        assertTrue(engine.tryFillCastingMold(tank, block));
        assertSame(recipe, engine.getCurrentCastingRecipe());
        assertEquals(200, tank.getCurrentLiquidAmount());
        assertEquals(List.of(cast), engine.getResultItems().getContent());

        tank.addLiquid(new LiquidAlloy(steel, 500));
        assertTrue(engine.tryFillCastingMold(tank, block));
        assertEquals(700, tank.getCurrentLiquidAmount());

        tank.consumeLiquid(500);
        assertFalse(engine.tryFillCastingMold(tank, block));
    }

    @Test
    @Disabled("CLANS-256: a cast into a result slot holding another item adds to that item instead")
    @DisplayName("a cast waits while the result slot holds a different item")
    void aCastWaitsForADifferentItemToBeTaken() {
        final CastingMoldRecipeRegistry molds = mock(CastingMoldRecipeRegistry.class);
        final SmelterProcessingEngine engine = new SmelterProcessingEngine(mock(SmeltingService.class), itemFactory,
                molds);
        final SmelterLiquidManager tank = new SmelterLiquidManager(1_000);
        tank.addLiquid(new LiquidAlloy(steel, 500));
        final SmartBlockInstance block = mock(SmartBlockInstance.class);
        when(block.getLocation()).thenReturn(location);
        final CastingMold swordMold = mock(CastingMold.class);
        final BaseItem sword = mock(BaseItem.class);
        final ItemInstance swordItem = item(stack(Material.IRON_SWORD, 1));
        when(itemFactory.create(sword)).thenReturn(swordItem);
        when(molds.findRecipeForAlloy(swordMold, steel))
                .thenReturn(Optional.of(new CastingMoldRecipe(swordMold, 300, steel, sword, itemFactory)));
        engine.setCastingMold(swordMold);
        final ItemInstance leftOver = item(stack(Material.IRON_INGOT, 1));
        engine.getResultItems().setContent(List.of(leftOver));

        engine.tryFillCastingMold(tank, block);

        assertEquals(500, tank.getCurrentLiquidAmount());
        assertEquals(List.of(leftOver), engine.getResultItems().getContent());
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
        when(stack.isSimilar(any())).thenAnswer(invocation -> {
            final ItemStack other = invocation.getArgument(0);
            return other != null && other.getType() == material;
        });
        return stack;
    }

    private static Alloy alloy(String name, float meltingPoint) {
        return new Alloy(name, name.toLowerCase(), mock(BaseItem.class), Color.GRAY, meltingPoint) {
        };
    }
}
