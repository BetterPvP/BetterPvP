package me.mykindos.betterpvp.core.item.component.impl;

import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.FakeItemData;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.ItemComponent;
import me.mykindos.betterpvp.core.item.component.impl.durability.DurabilityComponent;
import me.mykindos.betterpvp.core.item.component.impl.durability.DurabilityComponentSerializer;
import me.mykindos.betterpvp.core.item.component.impl.fuel.FuelComponent;
import me.mykindos.betterpvp.core.item.component.impl.fuel.FuelComponentSerializer;
import me.mykindos.betterpvp.core.item.component.impl.purity.ItemPurity;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponent;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponentSerializer;
import me.mykindos.betterpvp.core.item.component.impl.repair.RepairableComponent;
import me.mykindos.betterpvp.core.item.component.impl.repair.RepairableComponentSerializer;
import me.mykindos.betterpvp.core.item.component.impl.temper.TemperComponent;
import me.mykindos.betterpvp.core.item.component.impl.temper.TemperComponentSerializer;
import me.mykindos.betterpvp.core.item.temper.TemperProfile;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Item components are saved on the stack and read back against the base item")
class ComponentSerializersTest {

    private final FakeItemData data = new FakeItemData();

    @Test
    @DisplayName("temper comes back with its value and clocks, on the base item's profile or a medium one")
    void temperRoundTrips() {
        final TemperProfile fast = TemperProfile.fast();
        final TemperComponent spent = new TemperComponent(fast);
        spent.setTemper(0.25);
        spent.setTemperTime(1_000);
        spent.setLastDrainTime(2_000);
        final TemperComponentSerializer serializer = new TemperComponentSerializer();
        final PersistentDataContainer container = data.container();

        serializer.serialize(spent, container);
        final TemperComponent read = serializer.deserialize(item(new TemperComponent(fast), TemperComponent.class),
                container);

        assertEquals(0.25, read.getTemper());
        assertEquals(1_000, read.getTemperTime());
        assertEquals(2_000, read.getLastDrainTime());
        assertSame(fast, read.getProfile());
        assertEquals(TemperProfile.medium().getUseDuration(),
                serializer.deserialize(item(null, TemperComponent.class), container).getProfile().getUseDuration());

        serializer.serialize(spent, container);
        serializer.delete(spent, container);
        assertThrows(IllegalArgumentException.class,
                () -> serializer.deserialize(item(null, TemperComponent.class), container));
        assertEquals(TemperComponent.class, serializer.getType());
    }

    @Test
    @DisplayName("durability takes the base item's maximum, and damage never comes back above it")
    void durabilityFollowsTheBaseItem() {
        final DurabilityComponent worn = new DurabilityComponent(500);
        worn.setDamage(400);
        final DurabilityComponentSerializer serializer = new DurabilityComponentSerializer();
        final PersistentDataContainer container = data.container();
        serializer.serialize(worn, container);

        final DurabilityComponent unchanged = serializer.deserialize(item(null, DurabilityComponent.class), container);
        assertEquals(500, unchanged.getMaxDamage());
        assertEquals(400, unchanged.getDamage());

        final DurabilityComponent rebalanced = serializer.deserialize(
                item(new DurabilityComponent(300), DurabilityComponent.class), container);
        assertEquals(300, rebalanced.getMaxDamage());
        assertEquals(300, rebalanced.getDamage());

        serializer.delete(worn, container);
        assertThrows(IllegalArgumentException.class,
                () -> serializer.deserialize(item(null, DurabilityComponent.class), container));
    }

    @Test
    @DisplayName("purity comes back with whether it is attuned, and an unknown purity is refused")
    void purityRoundTrips() {
        final PurityComponentSerializer serializer = new PurityComponentSerializer();
        final PersistentDataContainer container = data.container();

        serializer.serialize(new PurityComponent(ItemPurity.PRISTINE, true), container);
        assertEquals(new PurityComponent(ItemPurity.PRISTINE, true),
                serializer.deserialize(item(null, PurityComponent.class), container));

        serializer.serialize(new PurityComponent(ItemPurity.FRAGILE, false), container);
        assertFalse(serializer.deserialize(item(null, PurityComponent.class), container).isAttuned());

        serializer.delete(new PurityComponent(ItemPurity.FRAGILE), container);
        serializer.delete(new PurityComponent(ItemPurity.FRAGILE), container);
        assertThrows(IllegalArgumentException.class,
                () -> serializer.deserialize(item(null, PurityComponent.class), container));

        container.set(new NamespacedKey("betterpvp", "purity"), PersistentDataType.STRING, "LEGENDARY");
        assertThrows(IllegalArgumentException.class,
                () -> serializer.deserialize(item(null, PurityComponent.class), container));
    }

    @Test
    @DisplayName("a repairable item keeps how much it has had restored, and fuel keeps its burn time and heat")
    void repairAndFuelRoundTrip() {
        final RepairableComponent repaired = new RepairableComponent();
        repaired.addRestored(120);
        final RepairableComponentSerializer repairs = new RepairableComponentSerializer();
        final PersistentDataContainer container = data.container();
        repairs.serialize(repaired, container);
        assertEquals(120, repairs.deserialize(item(null, RepairableComponent.class), container).getRestoredLifetime());
        repairs.delete(repaired, container);
        assertThrows(IllegalArgumentException.class,
                () -> repairs.deserialize(item(null, RepairableComponent.class), container));

        final FuelComponentSerializer fuel = new FuelComponentSerializer();
        final PersistentDataContainer coal = data.container();
        assertFalse(fuel.hasData(coal));
        fuel.serialize(new FuelComponent(8_000, 900f), coal);
        assertTrue(fuel.hasData(coal));
        final FuelComponent read = fuel.deserialize(item(null, FuelComponent.class), coal);
        assertEquals(8_000, read.getBurnTime());
        assertEquals(900f, read.getMaxTemperature());
        fuel.delete(read, coal);
        assertThrows(IllegalArgumentException.class, () -> fuel.deserialize(item(null, FuelComponent.class), coal));
    }

    private static <T extends ItemComponent> ItemInstance item(T baseComponent, Class<T> type) {
        final BaseItem base = mock(BaseItem.class);
        when(base.getComponent(any())).thenReturn(Optional.empty());
        when(base.getComponent(type)).thenReturn(Optional.ofNullable(baseComponent));
        final ItemInstance item = mock(ItemInstance.class);
        when(item.getBaseItem()).thenReturn(base);
        return item;
    }
}
