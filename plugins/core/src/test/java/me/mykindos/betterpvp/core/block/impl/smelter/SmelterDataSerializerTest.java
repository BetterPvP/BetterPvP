package me.mykindos.betterpvp.core.block.impl.smelter;

import me.mykindos.betterpvp.core.block.SmartBlockInstance;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.metal.casting.CastingMold;
import me.mykindos.betterpvp.core.metal.casting.CastingMoldRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.smelting.Alloy;
import me.mykindos.betterpvp.core.recipe.smelting.AlloyRegistry;
import me.mykindos.betterpvp.core.recipe.smelting.LiquidAlloy;
import me.mykindos.betterpvp.core.recipe.smelting.SmeltingService;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.io.IOException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("A smelter keeps its fire, tank and mold across saves")
class SmelterDataSerializerTest {

    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final ItemRegistry items = mock(ItemRegistry.class);
    private final AlloyRegistry alloys = mock(AlloyRegistry.class);
    private final SmeltingService smelting = mock(SmeltingService.class);
    private final SmelterDataSerializer serializer = new SmelterDataSerializer(itemFactory, smelting, alloys,
            mock(CastingMoldRecipeRegistry.class));
    private final Alloy steel = new Alloy("Steel", "steel", mock(BaseItem.class), Color.GRAY, 500f) {
    };

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        when(itemFactory.getItemRegistry()).thenReturn(items);
        when(alloys.getByName("Steel")).thenReturn(steel);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the fire, temperature, tank, mold and limits come back as they were saved")
    void everythingComesBack() throws IOException {
        final CastingMold mold = mock(CastingMold.class);
        when(items.getKey(mold)).thenReturn(new NamespacedKey("core", "ingot_mold"));
        when(items.getItem("core:ingot_mold")).thenReturn(mold);
        final SmelterData data = new SmelterData(smelting, itemFactory, mock(CastingMoldRecipeRegistry.class),
                30_000, 2_000);
        data.setBurnTime(1_500);
        data.setTemperature(320f);
        data.getLiquidManager().addLiquid(new LiquidAlloy(steel, 700));
        data.getProcessingEngine().setCastingMold(mold);

        final SmelterData read = serializer.deserializeFromBytes(serializer.serializeToBytes(data));

        assertEquals(30_000, read.getMaxBurnTime());
        assertEquals(2_000, read.getMaxLiquidCapacity());
        assertEquals(1_500, read.getBurnTime());
        assertEquals(320f, read.getTemperature());
        assertEquals(700, read.getCurrentLiquidAmount());
        assertSame(steel, read.getLiquidManager().getStoredLiquid().getAlloyType());
        assertSame(mold, read.getProcessingEngine().getCastingMold());
        assertEquals(1_300, read.getRemainingLiquidCapacity());
        assertEquals(SmelterData.class, serializer.getType());
    }

    @Test
    @DisplayName("an empty smelter comes back empty, and a liquid of an alloy that's gone is dropped")
    void emptyAndRetiredAlloys() throws IOException {
        final SmelterData empty = new SmelterData(smelting, itemFactory, mock(CastingMoldRecipeRegistry.class),
                10_000, 1_000);
        final SmelterData readEmpty = serializer.deserializeFromBytes(serializer.serializeToBytes(empty));
        assertNull(readEmpty.getProcessingEngine().getCastingMold());
        assertFalse(readEmpty.getLiquidManager().hasLiquid());

        empty.getLiquidManager().addLiquid(new LiquidAlloy(steel, 100));
        when(alloys.getByName("Steel")).thenThrow(new IllegalArgumentException("Unknown alloy: Steel"));
        assertFalse(serializer.deserializeFromBytes(serializer.serializeToBytes(empty)).getLiquidManager().hasLiquid());
    }

    @Test
    @DisplayName("a saved mold that is no longer a casting mold can't be loaded")
    void aMoldThatIsNoLongerAMoldFails() throws IOException {
        final CastingMold mold = mock(CastingMold.class);
        when(items.getKey(mold)).thenReturn(new NamespacedKey("core", "ingot_mold"));
        when(items.getItem("core:ingot_mold")).thenReturn(mock(BaseItem.class));
        final SmelterData data = new SmelterData(smelting, itemFactory, mock(CastingMoldRecipeRegistry.class),
                10_000, 1_000);
        data.getProcessingEngine().setCastingMold(mold);
        final byte[] saved = serializer.serializeToBytes(data);

        assertThrows(IOException.class, () -> serializer.deserializeFromBytes(saved));
    }

    @Test
    @DisplayName("an unlit smelter with no recipe ticks without melting or casting anything")
    void anIdleSmelterTicks() {
        final SmelterData data = new SmelterData(smelting, itemFactory, mock(CastingMoldRecipeRegistry.class),
                10_000, 1_000);
        when(smelting.findMatchingRecipe(anyMap())).thenReturn(Optional.empty());
        final SmartBlockInstance block = mock(SmartBlockInstance.class);
        when(block.getLocation()).thenReturn(new Location(MockBukkit.getMock().addSimpleWorld("forge"), 0, 64, 0));
        data.setTemperature(3f);

        data.onTick(block);

        assertFalse(data.isBurning());
        assertEquals(2f, data.getTemperature());
        assertEquals(0, data.getCurrentLiquidAmount());
    }
}
