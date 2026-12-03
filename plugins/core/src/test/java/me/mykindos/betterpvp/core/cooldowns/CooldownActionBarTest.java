package me.mykindos.betterpvp.core.cooldowns;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the cooldown line says: the ability's name, how far it has recharged and the seconds left, or that it is ready.
 * An item with several cooldowns shows the one closest to ready.
 */
class CooldownActionBarTest {

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aRunningCooldownShowsItsNameAndTheSecondsLeft() {
        final Cooldown running = new Cooldown("Leap", 10, System.currentTimeMillis(), false, true);

        final String shown = plain(CooldownActionBar.render(running));

        assertTrue(shown.matches("Leap .* (9\\.\\d|10\\.0)s"), shown);
    }

    @Test
    void anExpiredCooldownShowsAsRecharged() {
        final Cooldown expired = new Cooldown("Leap", 1, 0, false, true);

        final Component shown = CooldownActionBar.render(expired);

        assertEquals(NamedTextColor.GREEN, shown.children().getFirst().color());
        assertTrue(plain(shown).startsWith("Leap"));
    }

    @Test
    void theSiblingClosestToReadyIsChosen() {
        final long now = System.currentTimeMillis();
        final Cooldown slow = new Cooldown("slow", 30, now, false, true);
        final Cooldown quick = new Cooldown("quick", 5, now, false, true);
        final Map<String, Cooldown> active = Map.of("slow", slow, "quick", quick);

        assertSame(quick, CooldownActionBar.findLeastRemaining(active, List.of("slow", "quick", "absent")));
        assertNull(CooldownActionBar.findLeastRemaining(active, List.of("absent")));
    }

    @Test
    void aRegisteredDisplayNameReplacesTheRawName() {
        new CooldownLabels(null).registerDisplayName("raw-id-for-test", Component.text("Pretty Name"));

        assertEquals("Pretty Name", plain(CooldownLabels.displayName("raw-id-for-test")));
        assertEquals("unregistered", plain(CooldownLabels.displayName("unregistered")));
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
