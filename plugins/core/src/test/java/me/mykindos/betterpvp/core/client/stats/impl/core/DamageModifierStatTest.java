package me.mykindos.betterpvp.core.client.stats.impl.core;

import me.mykindos.betterpvp.core.client.stats.impl.utility.Relation;
import me.mykindos.betterpvp.core.combat.modifiers.DamageOperator;
import me.mykindos.betterpvp.core.combat.modifiers.ModifierType;
import org.json.JSONObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("A damage modifier stat keeps two decimals of its number")
class DamageModifierStatTest {

    private static final Pattern OPERAND = Pattern.compile("\"damageOperand\":([^,}]+)");

    @Test
    @DisplayName("0.285 and 0.2899 are the same stat, and both save as 0.29")
    void nearbyNumbersAreOneStat() {
        final DamageModifierStat first = overwhelm(0.285);
        final DamageModifierStat second = overwhelm(0.2899);

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
        assertEquals("0.29", saved(first));
        assertEquals("0.29", saved(second));
    }

    @Test
    @DisplayName("a number below the half rounds down, to another stat")
    void belowTheHalfRoundsDown() {
        assertEquals("0.28", saved(overwhelm(0.2849)));
        assertNotEquals(overwhelm(0.2849), overwhelm(0.285));
    }

    @Test
    @DisplayName("1.0 saves as 1, and numbers with two decimals or fewer are unchanged")
    void wholeAndShortNumbersAreKept() {
        assertEquals("1", saved(overwhelm(1.0)));
        assertEquals("-19999", saved(overwhelm(-19999)));
        assertEquals("0.8", saved(overwhelm(0.8)));
        assertEquals("1.33", saved(overwhelm(1.33)));
    }

    @Test
    @DisplayName("a number too small to keep saves as 0, without a sign")
    void tinyNumbersSaveAsZero() {
        assertEquals("0", saved(overwhelm(3.4e-11)));
        assertEquals("0", saved(overwhelm(-3.4e-11)));
    }

    @Test
    @DisplayName("a stat read back from saved data is rounded the same way")
    void loadedDataIsRounded() {
        final JSONObject data = new JSONObject().put("relation", "DEALT").put("damageOperand", 0.2899);

        final DamageModifierStat loaded = DamageModifierStat.fromData(DamageModifierStat.STAT_TYPE, data, null);

        assertEquals("0.29", saved(loaded));
    }

    @Test
    @DisplayName("a stat with no number, as the filters build, still has none, and a number JSON can't hold is left alone")
    void missingAndNonFiniteNumbersAreLeft() {
        final DamageModifierStat filter = DamageModifierStat.builder().relation(Relation.DEALT).name("Overwhelm").build();
        assertFalse(filter.getJsonData().has("damageOperand"));

        // Building one doesn't throw in the middle of a damage event; the save rejects it, as it did before
        assertEquals(overwhelm(Double.NaN), overwhelm(Double.NaN));
        assertNull(DamageModifierStat.builder().relation(Relation.DEALT).damageOperand(null).build()
                .getJsonData().opt("damageOperand"));
    }

    private static DamageModifierStat overwhelm(double operand) {
        return DamageModifierStat.builder()
                .relation(Relation.DEALT)
                .name("Overwhelm")
                .damageOperator(DamageOperator.FLAT)
                .modifierType(ModifierType.ABILITY)
                .damageOperand(operand)
                .build();
    }

    /** The number as the stat's data is sent to Postgres. */
    private static String saved(DamageModifierStat stat) {
        final Matcher matcher = OPERAND.matcher(stat.getJsonData().toString());
        assertTrue(matcher.find(), "no damageOperand in " + stat.getJsonData());
        return matcher.group(1);
    }
}
