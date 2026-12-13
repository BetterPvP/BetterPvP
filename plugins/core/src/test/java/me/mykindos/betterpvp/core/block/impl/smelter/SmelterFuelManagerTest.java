package me.mykindos.betterpvp.core.block.impl.smelter;

import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.fuel.FuelComponent;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Smelter fuel burns one piece at a time and heats toward its maximum")
class SmelterFuelManagerTest {

    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private Location location;

    @BeforeEach
    void setUp() {
        location = new Location(MockBukkit.mock().addSimpleWorld("forge"), 0, 64, 0);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a piece is taken from the stack only when the fire is out, and its burn time starts")
    void onePieceAtATime() {
        final SmelterFuelManager fuel = new SmelterFuelManager(itemFactory, 60_000);
        final ItemStack coal = stack(3);
        fuel.getFuelItems().setContent(List.of(fuel(coal, 1_000, 100)));

        assertTrue(fuel.tryConsumeFuel(location));
        assertEquals(2, coal.getAmount());
        assertEquals(1_000, fuel.getBurnTime());
        assertEquals(1_000, fuel.getLastBurnTime());
        assertFalse(fuel.tryConsumeFuel(location));
        assertEquals(2, coal.getAmount());
    }

    @Test
    @DisplayName("burning heats two degrees a tick up to the fuel's maximum")
    void burningHeatsToTheMaximum() {
        final SmelterFuelManager fuel = new SmelterFuelManager(itemFactory, 60_000);
        fuel.getFuelItems().setContent(List.of(fuel(stack(5), 10_000, 5)));
        fuel.tryConsumeFuel(location);

        fuel.updatePerTick();
        assertEquals(2f, fuel.getTemperature());
        fuel.updatePerTick();
        fuel.updatePerTick();
        assertEquals(5f, fuel.getTemperature());
        assertEquals(9_850, fuel.getBurnTime());
    }

    @Test
    @DisplayName("fuel that burns longer than the smelter allows is left in the slot")
    void longFuelIsRefused() {
        final SmelterFuelManager fuel = new SmelterFuelManager(itemFactory, 500);
        final ItemStack coal = stack(1);
        fuel.getFuelItems().setContent(List.of(fuel(coal, 1_000, 100)));

        assertFalse(fuel.tryConsumeFuel(location));
        assertEquals(1, coal.getAmount());
        assertFalse(fuel.isBurning());
    }

    @Test
    @DisplayName("the last piece of fuel still heats the smelter while it burns")
    void theLastPieceHeats() {
        final SmelterFuelManager fuel = new SmelterFuelManager(itemFactory, 60_000);
        fuel.getFuelItems().setContent(List.of(fuel(stack(1), 1_000, 100)));

        assertTrue(fuel.tryConsumeFuel(location));
        assertTrue(fuel.getFuelItems().getContent().isEmpty());
        fuel.updatePerTick();

        assertEquals(2f, fuel.getTemperature());
    }

    @Test
    @DisplayName("the smelter heats toward the burning piece's maximum, not the next piece's")
    void heatsTowardTheBurningPiece() {
        final SmelterFuelManager fuel = new SmelterFuelManager(itemFactory, 60_000);
        fuel.getFuelItems().setContent(List.of(fuel(stack(1), 1_000, 5)));
        assertTrue(fuel.tryConsumeFuel(location));
        fuel.getFuelItems().setContent(List.of(fuel(stack(1), 1_000, 100)));

        fuel.updatePerTick();
        fuel.updatePerTick();
        fuel.updatePerTick();
        fuel.updatePerTick();

        assertEquals(5f, fuel.getTemperature());
    }

    private ItemInstance fuel(ItemStack stack, long burnTime, float maxTemperature) {
        final ItemInstance instance = mock(ItemInstance.class);
        final FuelComponent component = new FuelComponent(burnTime, maxTemperature);
        when(instance.createItemStack()).thenReturn(stack);
        when(instance.getComponent(FuelComponent.class)).thenReturn(Optional.of(component));
        when(itemFactory.fromItemStack(stack)).thenReturn(Optional.of(instance));
        return instance;
    }

    private static ItemStack stack(int amount) {
        final ItemStack stack = mock(ItemStack.class);
        final int[] current = {amount};
        when(stack.getType()).thenReturn(Material.COAL);
        when(stack.getAmount()).thenAnswer(invocation -> current[0]);
        doAnswer(invocation -> current[0] = invocation.getArgument(0)).when(stack).setAmount(anyInt());
        return stack;
    }
}
