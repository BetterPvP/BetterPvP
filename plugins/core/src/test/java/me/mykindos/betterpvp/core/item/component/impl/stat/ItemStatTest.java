package me.mykindos.betterpvp.core.item.component.impl.stat;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Item stats roll within ranges, merge and stack on an item")
class ItemStatTest {

    private static final StatType<Double> DAMAGE = StatType.builder(new NamespacedKey("test", "damage"), Double.class)
            .name("test.damage").valuePredicate(value -> value >= 0).build();
    private static final StatType<Double> SPEED = StatType.builder(new NamespacedKey("test", "speed"), Double.class)
            .name("test.speed").shortName("test.speed.short").percentage(true).build();
    private static final StatType<Integer> SLOTS = StatType.builder(new NamespacedKey("test", "slots"), Integer.class)
            .name("test.slots").build();

    @Test
    @DisplayName("a stat type picks its arithmetic, format and colour from its value type")
    void typesDefaultFromTheirValueType() {
        assertEquals("+2.5", DAMAGE.stringValue(2.5));
        assertEquals("+25%", SPEED.stringValue(0.25));
        assertEquals("-10%", SPEED.stringValue(-0.1));
        assertEquals("+3", SLOTS.stringValue(3));
        assertEquals("+300%", StatType.builder(new NamespacedKey("test", "pct"), Integer.class).name("x")
                .percentage(true).build().stringValue(3));
        assertEquals(ItemStat.GREEN, DAMAGE.getValueColor(0d));
        assertEquals(ItemStat.RED, SLOTS.getValueColor(-1));
        assertEquals(5.0, DAMAGE.merge(2.0, 3.0));
        assertEquals("test.speed.short", SPEED.getShortName());
        assertEquals("test.damage", DAMAGE.getShortName());
        assertEquals(2, SLOTS.multiply(5, 0.5));
        assertEquals(1, SLOTS.fromDouble(1.9));
        assertEquals(2.0, DAMAGE.min(2.0, 3.0));
        assertThrows(IllegalArgumentException.class,
                () -> StatType.builder(new NamespacedKey("test", "text"), String.class).build());
    }

    @Test
    @DisplayName("a type's own format, colour and merge replace the defaults, and types are equal by key")
    void customBehaviourReplacesTheDefaults() {
        final StatType<Double> custom = StatType.builder(new NamespacedKey("test", "damage"), Double.class)
                .name("x").stringValueProvider(value -> "~" + value).valueColorProvider(value -> ItemStat.BLUE)
                .mergeFunction(Math::max).displayColor(TextColor.color(1, 2, 3)).build();

        assertEquals("~1.0", custom.stringValue(1.0));
        assertEquals(ItemStat.BLUE, custom.getValueColor(-5.0));
        assertEquals(3.0, custom.merge(3.0, 1.0));
        assertEquals(DAMAGE, custom);
        assertEquals(DAMAGE.hashCode(), custom.hashCode());
        assertNotEquals(SPEED, custom);
    }

    @Test
    @DisplayName("a biased roll moves from min to max with the bias, clamped, and a flat range always gives its value")
    void biasedRollsInterpolate() {
        assertEquals(2.0, DAMAGE.randomBetweenBiased(2.0, 6.0, -1));
        assertEquals(4.0, DAMAGE.randomBetweenBiased(2.0, 6.0, 0.5));
        assertEquals(6.0, DAMAGE.randomBetweenBiased(2.0, 6.0, 7));
        assertEquals(3, SLOTS.randomBetweenBiased(1, 4, 0.6));
        assertEquals(4, SLOTS.randomBetween(4, 4));
        assertEquals(4.0, DAMAGE.randomBetween(4.0, 4.0));
        for (int i = 0; i < 50; i++) {
            final int slots = SLOTS.randomBetween(1, 3);
            assertTrue(slots >= 1 && slots <= 3, "rolled " + slots);
            final double damage = DAMAGE.randomBetween(1.0, 3.0);
            assertTrue(damage >= 1 && damage <= 3, "rolled " + damage);
        }
    }

    @Test
    @DisplayName("a stat rejects a value its type forbids, and its range spans one either side by default")
    void statsValidateAndDefaultTheirRange() {
        assertThrows(IllegalArgumentException.class, () -> new ItemStat<>(DAMAGE, -1.0));
        assertThrows(NullPointerException.class, () -> new ItemStat<Double>(null, 1.0));

        final ItemStat<Double> stat = new ItemStat<>(DAMAGE, 5.0);
        assertEquals(4.0, stat.getRangeMin());
        assertEquals(6.0, stat.getRangeMax());
        assertEquals(0.0, stat.getRangeMinFlatModifier());
        assertEquals(4.5, stat.withRangeMinFlatModifier(0.5).getRangeMin());
        assertEquals(7.0, stat.withValue(7.0).getValue());
        assertEquals(10.0, stat.withRanges(1.0, 10.0).getRangeMax());
        assertEquals(8.0, stat.merge(new ItemStat<>(DAMAGE, 3.0)).getValue());
        assertThrows(IllegalArgumentException.class, () -> stat.merge(new ItemStat<>(SPEED, 0.1)));
        assertEquals(stat, stat.copy());
        assertEquals(stat.hashCode(), stat.copy().hashCode());
        assertEquals("+5", stat.stringValue());
        assertEquals(ItemStat.GREEN, stat.getValueColor());
    }

    @Test
    @DisplayName("an augmentation raises the range floor, by a flat amount or a share of the value, never past the top")
    void augmentationsRaiseTheFloor() {
        final ItemStat<Double> stat = new ItemStat<>(DAMAGE, 8.0, 2.0, 10.0);

        assertEquals(5.0, new StatAugmentation(DAMAGE, 1, 3, StatAugmentation.Operation.ADD).apply(stat).getRangeMin());
        assertEquals(6.0, new StatAugmentation(DAMAGE, 1, 0.5, StatAugmentation.Operation.ADD_PERCENTAGE)
                .apply(stat).getRangeMin());
        assertEquals(10.0, new StatAugmentation(DAMAGE, 3, 50, StatAugmentation.Operation.ADD).apply(stat).getRangeMin());
        assertEquals(7.0, new StatAugmentation(DAMAGE, 1, 2, StatAugmentation.Operation.ADD)
                .apply(stat.withRangeMinFlatModifier(3.0)).getRangeMin());
    }

    @Test
    @DisplayName("on an item a modifier replaces the base stat of its type, and others are added after")
    void modifiersReplaceBaseStats() {
        final StatContainerComponent stats = new StatContainerComponent(
                List.of(new ItemStat<>(DAMAGE, 5.0), new ItemStat<>(SPEED, 0.1)));
        stats.withModifierStat(new ItemStat<>(DAMAGE, 7.0)).withModifierStat(new ItemStat<>(SLOTS, 2));
        stats.withModifierStat(new ItemStat<>(DAMAGE, 8.0));

        assertEquals(List.of(new ItemStat<>(DAMAGE, 8.0), new ItemStat<>(SPEED, 0.1), new ItemStat<>(SLOTS, 2)),
                stats.getStats());
        assertEquals(Optional.of(new ItemStat<>(SPEED, 0.1)), stats.getStat(SPEED));
        assertTrue(stats.hasStat(SLOTS));
        assertEquals(2, stats.getModifierStats().size());

        stats.withBaseStat(new ItemStat<>(SPEED, 0.3)).withBaseStat(new ItemStat<>(SLOTS, 1));
        assertEquals(3, stats.getBaseStats().size());
        assertEquals(stats, stats.copy());
        assertEquals(stats.hashCode(), stats.copy().hashCode());
        assertEquals(3, stats.getLines(null).size());

        stats.withoutModifierStat(castStatClass()).withoutBaseStat(castStatClass());
        assertTrue(stats.getStats().isEmpty());
        assertFalse(new StatContainerComponent().hasStat(DAMAGE));
        assertEquals(Integer.MAX_VALUE, stats.getRenderPriority());
    }

    @Test
    @DisplayName("a type registry refuses the same key twice")
    void theRegistryRefusesDuplicates() {
        final StatTypeRegistry registry = TestStatTypes.registry(DAMAGE);

        assertThrows(IllegalArgumentException.class, () -> registry.register(DAMAGE));
        assertEquals(Optional.of(DAMAGE), registry.getType(DAMAGE.getKey()));
        assertEquals(1, registry.getAllTypes().size());
        StatTypes.registerAll(new StatTypeRegistry());
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends ItemStat<?>> castStatClass() {
        return (Class<? extends ItemStat<?>>) (Class<?>) ItemStat.class;
    }
}
