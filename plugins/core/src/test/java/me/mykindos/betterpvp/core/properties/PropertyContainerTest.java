package me.mykindos.betterpvp.core.properties;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A property container holds named values, by name or by enum constant, and reads them as numbers when asked. */
@DisplayName("A property container")
class PropertyContainerTest {

    private enum Stat { KILLS, DEATHS, NAME }

    private final Holder holder = new Holder();

    @Test
    @DisplayName("a property put under an enum constant reads back by that constant and by its name")
    void putAndGet() {
        holder.putProperty(Stat.KILLS, 4);

        assertEquals(Optional.of(4), holder.getProperty(Stat.KILLS));
        assertEquals(Optional.of(4), holder.getProperty("KILLS"));
        assertTrue(holder.getProperty(Stat.DEATHS).isEmpty());
        assertEquals(4, holder.getIntProperty(Stat.KILLS));
        assertEquals(0, holder.getIntProperty(Stat.DEATHS));
        assertEquals(0L, holder.getLongProperty(Stat.DEATHS));
    }

    @Test
    @DisplayName("incrementing adds to the number held, starting from nothing, and keeps it as a whole number")
    void increments() {
        holder.incrementProperty(Stat.KILLS, 2);
        holder.incrementProperty("KILLS", 3);

        assertEquals(5L, holder.getLongProperty(Stat.KILLS));
    }

    @Test
    @DisplayName("incrementing something that isn't a number leaves it as it was")
    void incrementsOnlyNumbers() {
        holder.putProperty(Stat.NAME, "Steve");

        holder.incrementProperty(Stat.NAME, 1);

        assertEquals(Optional.of("Steve"), holder.getProperty(Stat.NAME));
    }

    @Test
    @DisplayName("a property put silently is held all the same, and removing it forgets it")
    void silentAndRemove() {
        holder.putProperty("TITLE", "Champion", true);
        assertEquals(Optional.of("Champion"), holder.getProperty("TITLE"));

        holder.removeProperty("TITLE");
        assertTrue(holder.getProperty("TITLE").isEmpty());
    }

    @Test
    @DisplayName("saving goes through the container's own save")
    void saves() {
        holder.saveProperty(Stat.DEATHS, 9);

        assertEquals(Map.of("DEATHS", 9), holder.saved);
    }

    @Test
    @DisplayName("booleans, numbers and digit strings are read as whole numbers, missing ones as 0")
    void forcesNumbers() {
        assertEquals(1L, PropertyContainer.forceNumber(true));
        assertEquals(0L, PropertyContainer.forceNumber(false));
        assertEquals(7L, PropertyContainer.forceNumber(7.9));
        assertEquals(12L, PropertyContainer.forceNumber((Object) "12"));
        assertThrows(NumberFormatException.class, () -> PropertyContainer.forceNumber((Object) "twelve"));

        holder.putProperty(Stat.KILLS, true);
        assertEquals(1L, holder.forceNumber(Stat.KILLS));
        assertEquals(0L, holder.forceNumber(Stat.DEATHS));
    }

    private static final class Holder extends PropertyContainer {

        private final Map<String, Object> saved = new HashMap<>();

        @Override
        public void saveProperty(String key, Object object) {
            saved.put(key, object);
            putProperty(key, object);
        }
    }
}
