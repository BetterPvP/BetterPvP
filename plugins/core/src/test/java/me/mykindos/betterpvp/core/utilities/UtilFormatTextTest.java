package me.mykindos.betterpvp.core.utilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Text helpers the chat filter, menus and commands use: leetspeak normalising and mapping a match back to the
 * original text, names and enum strings, roman numerals, articles and hashing.
 */
class UtilFormatTextTest {

    @AfterEach
    void tearDown() {
        if (MockBukkit.isMocked()) {
            MockBukkit.unmock();
        }
    }

    @Test
    @DisplayName("Normalising lower-cases, undoes leetspeak, drops symbols and keeps at most two repeats")
    void normalising() {
        assertEquals("hello", UtilFormat.normalize("H3LL0"));
        assertEquals("baadwordi", UtilFormat.normalize("b@@@d w0rd!"), "! is leetspeak for i");
        assertEquals("stati", UtilFormat.normalize("$+@+!"));
        assertNull(UtilFormat.normalize(null));
    }

    @Test
    @DisplayName("A match in the normalised text maps back to the original letters, repeats at its end included")
    void matchesMapBackToTheOriginal() {
        final String original = "you are b@@@d!";
        final String normalized = UtilFormat.normalize(original);
        final int start = normalized.indexOf("baad");

        assertArrayEquals(new int[]{8, 13}, UtilFormat.getOriginalIndices(original, start, start + 4));
        assertArrayEquals(new int[]{0, 0}, UtilFormat.getOriginalIndices(null, 0, 1));
        assertArrayEquals(new int[]{0, 0}, UtilFormat.getOriginalIndices("abc", 2, 1));
        assertArrayEquals(new int[]{0, 3}, UtilFormat.getOriginalIndices("abc", 9, 12));
    }

    @Test
    @DisplayName("Strings with enough shared letters count as similar")
    void similarity() {
        assertTrue(UtilFormat.isSimilar("Steve", "steve"));
        assertTrue(UtilFormat.isSimilar("Steve", "Steven"));
        assertFalse(UtilFormat.isSimilar("Steve", "Qwxyz"));
        assertFalse(UtilFormat.isSimilar("abc", "abd", 0.9));
    }

    @Test
    @DisplayName("Enum names read as words and words become enum names")
    void enumNames() {
        assertEquals("Diamond Sword", UtilFormat.cleanString("DIAMOND_SWORD"));
        assertEquals("DIAMOND_SWORD", UtilFormat.toEnumString("diamond sword"));
        assertEquals("", UtilFormat.toEnumString(null));
    }

    @Test
    @DisplayName("Roman numerals cover one to ten, and other numbers are written as digits")
    void romanNumerals() {
        assertEquals("I", UtilFormat.getRomanNumeral(1));
        assertEquals("III", UtilFormat.getRomanNumeral(3));
        assertEquals("IV", UtilFormat.getRomanNumeral(4));
        assertEquals("VII", UtilFormat.getRomanNumeral(7));
        assertEquals("IX", UtilFormat.getRomanNumeral(9));
        assertEquals("X", UtilFormat.getRomanNumeral(10));
        assertEquals("11", UtilFormat.getRomanNumeral(11));
        assertEquals("0", UtilFormat.getRomanNumeral(0));
    }

    @Test
    @DisplayName("The article is an before a vowel and a otherwise")
    void articles() {
        assertEquals("an", UtilFormat.getIndefiniteArticle("Axe"));
        assertEquals("an", UtilFormat.getIndefiniteArticle("ugly sword"));
        assertEquals("a", UtilFormat.getIndefiniteArticle("Bow"));
        assertEquals("", UtilFormat.getIndefiniteArticle(""));
        assertEquals("", UtilFormat.getIndefiniteArticle(null));
    }

    @Test
    @DisplayName("Colour codes are stripped, and a spoofed name hides a zero-width character after its first letter")
    void colourAndNames() {
        assertEquals("Red text", UtilFormat.stripColor(UtilFormat.COLOR_CHAR + "cRed " + UtilFormat.COLOR_CHAR + "ltext"));
        assertNull(UtilFormat.stripColor(null));
        assertEquals("S‌teve", UtilFormat.spoofNameForLunar("Steve"));
    }

    @Test
    @DisplayName("An address hashes the same with the same pepper and differently with another")
    void hashing() {
        final String hash = UtilFormat.hashWithSalt("127.0.0.1", "pepper");

        assertEquals(64, hash.length());
        assertEquals(hash, UtilFormat.hashWithSalt("127.0.0.1", "pepper"));
        assertNotEquals(hash, UtilFormat.hashWithSalt("127.0.0.1", "other"));
    }

    @Test
    @DisplayName("Online status is green for a player on this server and red otherwise")
    void onlineStatus() {
        final ServerMock server = MockBukkit.mock();
        final UUID here = server.addPlayer().getUniqueId();

        assertEquals("<green>", UtilFormat.getOnlineStatus(here.toString()));
        assertEquals("<red>", UtilFormat.getOnlineStatus(UUID.randomUUID()));
    }
}
