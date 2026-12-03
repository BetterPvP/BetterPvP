package me.mykindos.betterpvp.core.scene.effect;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("An effect instruction is a kind followed by named parameters, read under any of their names")
class ScriptSpecTest {

    @Test
    @DisplayName("the kind is lower-cased, keys are case-insensitive and a bare word is a flag")
    void kindKeysAndFlags() {
        final ScriptSpec spec = ScriptSpec.parse("  Particle; T = flame ;; force ;C=4 ");

        assertEquals("particle", spec.kind());
        assertTrue(spec.hasArguments());
        assertEquals(Optional.of("flame"), spec.get("t"));
        assertTrue(spec.getBoolean(false, "force"));
        assertEquals(4, spec.getInt(1, "c", "count"));
    }

    @Test
    @DisplayName("the first name present wins, and empty or missing values fall back to the default")
    void aliasesAndDefaults() {
        final ScriptSpec spec = ScriptSpec.parse("sound;volume=0.5;v=;p=1.2");

        assertEquals(0.5, spec.getDouble(1, "v", "volume"));
        assertEquals(1.2, spec.getDouble(1, "p", "pitch"));
        assertEquals(7, spec.getInt(7, "count"));
        assertEquals("fallback", spec.getString("fallback", "s"));
        assertFalse(spec.getBoolean(false, "force"));
        assertEquals(Optional.empty(), spec.get("v"));
    }

    @Test
    @DisplayName("a blank instruction has no kind and no parameters")
    void blankInstructions() {
        final ScriptSpec spec = ScriptSpec.parse("   ");

        assertEquals("", spec.kind());
        assertFalse(spec.hasArguments());
        assertFalse(ScriptSpec.parse("sound").hasArguments());
    }

    @Test
    @DisplayName("a vector is three numbers, or one number for all three axes")
    void vectors() {
        final ScriptSpec spec = ScriptSpec.parse("particle;o=0.5;at=1, 2 ,3");

        assertEquals(new Vector(0.5, 0.5, 0.5), spec.getVector(null, "o"));
        assertEquals(new Vector(1, 2, 3), spec.getVector(null, "at"));
        assertNull(spec.getVector(null, "missing"));
    }

    @Test
    @DisplayName("numbers and vectors that don't read are refused with what was written")
    void badValuesAreRefused() {
        final ScriptSpec spec = ScriptSpec.parse("particle;c=lots;v=loud;o=1,2;at=a,b,c");

        assertEquals("'lots' is not a whole number",
                assertThrows(IllegalArgumentException.class, () -> spec.getInt(1, "c")).getMessage());
        assertEquals("'loud' is not a number",
                assertThrows(IllegalArgumentException.class, () -> spec.getDouble(1, "v")).getMessage());
        assertEquals("'1,2' needs 1 or 3 comma-separated numbers",
                assertThrows(IllegalArgumentException.class, () -> spec.getVector(null, "o")).getMessage());
        assertEquals("'a,b,c' is not a vector",
                assertThrows(IllegalArgumentException.class, () -> spec.getVector(null, "at")).getMessage());
    }
}
