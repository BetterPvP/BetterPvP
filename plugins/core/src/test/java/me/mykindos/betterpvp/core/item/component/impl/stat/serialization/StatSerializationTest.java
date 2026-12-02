package me.mykindos.betterpvp.core.item.component.impl.stat.serialization;

import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.FakeItemData;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.stat.ItemStat;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatType;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatTypes;
import me.mykindos.betterpvp.core.item.component.impl.stat.TestStatTypes;
import me.mykindos.betterpvp.core.item.component.serialization.impl.StatContainerSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Rolled stats are saved as a place in their range and read back against the base item")
class StatSerializationTest {

    private static final StatType<Double> DAMAGE = StatType.builder(new NamespacedKey("test", "damage"), Double.class)
            .name("test.damage").build();
    private static final StatType<Integer> SLOTS = StatType.builder(new NamespacedKey("test", "slots"), Integer.class)
            .name("test.slots").build();

    private final FakeItemData data = new FakeItemData();
    private final StatSerializationRegistry registry = new StatSerializationRegistry(TestStatTypes.registry(DAMAGE, SLOTS));

    @Test
    @DisplayName("a double stat comes back at the same place in its range")
    void aDoubleStatRoundTrips() {
        final ItemInstance item = itemWithBase(new ItemStat<>(DAMAGE, 6.0, 2.0, 10.0));
        final ItemStat<Double> rolled = new ItemStat<>(DAMAGE, 7.0, 2.0, 10.0, 1.0);
        final PersistentDataContainer container = data.container();

        registry.getSerializer(rolled).serialize(rolled, container);
        final ItemStat<Double> read = read(container, item);

        assertEquals(rolled, read);
    }

    @Test
    @DisplayName("the base item's new range moves a saved stat to the same place in it")
    void aRebalancedRangeMovesTheStat() {
        final ItemStat<Double> rolled = new ItemStat<>(DAMAGE, 4.0, 2.0, 10.0);
        final PersistentDataContainer container = data.container();
        registry.getSerializer(rolled).serialize(rolled, container);

        final ItemInstance rebalanced = itemWithBase(new ItemStat<>(DAMAGE, 20.0, 10.0, 50.0));
        assertEquals(20.0, read(container, rebalanced).getValue());
    }

    @Test
    @DisplayName("a value outside its range is saved at the nearest end, and a flat range in the middle")
    void outOfRangeValuesAreClamped() {
        final ItemInstance item = itemWithBase(new ItemStat<>(DAMAGE, 6.0, 2.0, 10.0));
        final ItemStat<Double> tooHigh = new ItemStat<>(DAMAGE, 50.0, 2.0, 10.0);
        final PersistentDataContainer container = data.container();
        registry.getSerializer(tooHigh).serialize(tooHigh, container);
        assertEquals(10.0, read(container, item).getValue());

        final ItemStat<Double> flat = new ItemStat<>(DAMAGE, 3.0, 3.0, 3.0);
        final PersistentDataContainer flatContainer = data.container();
        registry.getSerializer(flat).serialize(flat, flatContainer);
        assertEquals(6.0, read(flatContainer, item).getValue());
    }

    @Test
    @DisplayName("an integer stat on a range end comes back unchanged, and deleting removes it")
    void anIntegerStatRoundTrips() {
        final ItemInstance item = itemWithBase(new ItemStat<>(SLOTS, 2, 0, 4));
        final ItemStat<Integer> rolled = new ItemStat<>(SLOTS, 4, 0, 4);
        final PersistentDataContainer container = data.container();

        registry.getSerializer(rolled).serialize(rolled, container);
        final StatDeserializer<?> deserializer = deserializer(container);
        assertEquals(rolled, deserializer.deserialize(item, container));

        registry.getSerializerForValueType(Integer.class).delete(rolled, container);
        assertFalse(deserializer.hasData(container));
    }

    @Test
    @Disabled("CLANS-255: an integer stat can read back one lower than it was saved")
    @DisplayName("an integer stat in the middle of its range comes back unchanged")
    void anIntegerStatInTheMiddleRoundTrips() {
        final ItemInstance item = itemWithBase(new ItemStat<>(SLOTS, 50, 0, 100));
        final ItemStat<Integer> rolled = new ItemStat<>(SLOTS, 29, 0, 100);
        final PersistentDataContainer container = data.container();

        registry.getSerializer(rolled).serialize(rolled, container);

        assertEquals(29, read(container, item).getValue());
    }

    @Test
    @DisplayName("an unknown stat type, a stat the base item lacks, or an unsupported value type is refused")
    void unreadableStatsAreRefused() {
        final ItemInstance item = itemWithBase(new ItemStat<>(DAMAGE, 6.0));
        final StatType<Double> retired = StatType.builder(new NamespacedKey("test", "retired"), Double.class)
                .name("x").build();
        final PersistentDataContainer unknown = data.container();
        registry.getSerializer(new ItemStat<>(retired, 1.0)).serialize(new ItemStat<>(retired, 1.0), unknown);
        assertThrows(IllegalStateException.class, () -> deserializer(unknown).deserialize(item, unknown));

        final PersistentDataContainer missing = data.container();
        registry.getSerializer(new ItemStat<>(SLOTS, 1)).serialize(new ItemStat<>(SLOTS, 1), missing);
        assertThrows(IllegalStateException.class, () -> deserializer(missing).deserialize(item, missing));

        assertThrows(IllegalArgumentException.class, () -> registry.getSerializerForValueType(String.class));
        assertTrue(registry.canDeserialize(StatTypes.MELEE_DAMAGE.getKey()));
        assertFalse(registry.canDeserialize(DAMAGE.getKey()));
        assertTrue(registry.getDeserializer(StatTypes.HEALTH.getKey()).isPresent());
    }

    @Test
    @DisplayName("an item saves only its modifier stats, reads them back over its base stats, and drops ones it can't read")
    void anItemSavesItsModifiers() {
        final ItemStat<Double> base = new ItemStat<>(DAMAGE, 6.0, 2.0, 10.0);
        final ItemInstance item = itemWithBase(base);
        final StatContainerSerializer serializer = new StatContainerSerializer(registry);
        final StatContainerComponent stats = new StatContainerComponent(List.of(base),
                List.of(new ItemStat<>(DAMAGE, 9.0, 2.0, 10.0), new ItemStat<>(SLOTS, 1)));
        final PersistentDataContainer container = data.container();

        serializer.serialize(stats, container);
        final StatContainerComponent read = serializer.deserialize(item, container);

        assertEquals(List.of(base), read.getBaseStats());
        assertEquals(List.of(new ItemStat<>(DAMAGE, 9.0, 2.0, 10.0)), read.getModifierStats());
        serializer.delete(stats, container);
        assertThrows(IllegalArgumentException.class, () -> serializer.deserialize(item, container));
    }

    @SuppressWarnings("unchecked")
    private <T> ItemStat<T> read(PersistentDataContainer container, ItemInstance item) {
        return (ItemStat<T>) deserializer(container).deserialize(item, container);
    }

    private StatDeserializer<?> deserializer(PersistentDataContainer container) {
        return registry.getAllDeserializers().values().stream()
                .filter(candidate -> candidate.hasData(container))
                .findFirst()
                .orElseThrow();
    }

    private static ItemInstance itemWithBase(ItemStat<?> base) {
        final BaseItem baseItem = mock(BaseItem.class);
        when(baseItem.getComponent(StatContainerComponent.class))
                .thenReturn(Optional.of(new StatContainerComponent(List.of(base))));
        final ItemInstance item = mock(ItemInstance.class);
        when(item.getBaseItem()).thenReturn(baseItem);
        return item;
    }
}
