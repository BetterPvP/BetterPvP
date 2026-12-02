package me.mykindos.betterpvp.core.interaction.context;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The data an interaction keeps for the whole chain, and the data it keeps for one execution. */
class InteractionContextTest {

    private static final ChainKey<Integer> COMBO = ChainKey.ofInt("combo");
    private static final ChainKey<String> TARGET = ChainKey.of("target");
    private static final ExecutionKey<Double> CHARGE = ExecutionKey.ofDouble("charge");
    private static final ExecutionKey<String> NOTE = ExecutionKey.of("note");

    @Test
    void aNewChainKnowsWhenItStarted() {
        final InteractionContext context = new InteractionContext();

        assertTrue(context.has(InteractionContext.CHAIN_START_TIME));
        assertTrue(context.get(InteractionContext.CHAIN_START_TIME).orElseThrow() <= System.currentTimeMillis());
    }

    @Test
    void chainValuesAreSetReadCountedAndRemoved() {
        final InteractionContext context = new InteractionContext();

        assertEquals(Optional.empty(), context.get(TARGET));
        assertNull(context.getOrNull(TARGET));
        assertEquals("nobody", context.getOrDefault(TARGET, "nobody"));
        context.set(TARGET, "zombie");
        assertEquals("zombie", context.getOrNull(TARGET));

        assertEquals(1, context.increment(COMBO, 1));
        assertEquals(3, context.increment(COMBO, 2));

        assertEquals(Optional.of("zombie"), context.remove(TARGET));
        assertEquals(Optional.empty(), context.remove(TARGET));
        assertFalse(context.has(TARGET));
    }

    @Test
    void aDefaultIsReadButNeverCountsAsSet() {
        final ChainKey<Integer> stacks = ChainKey.ofInt("stacks", 2);
        final ExecutionKey<Boolean> charged = ExecutionKey.ofBoolean("charged", true);
        final InteractionContext context = new InteractionContext();

        assertEquals(Optional.of(2), context.get(stacks));
        assertEquals(Optional.empty(), context.getExplicit(stacks));
        assertFalse(context.has(stacks));
        assertEquals(Optional.of(true), context.get(charged));
        assertEquals(Optional.empty(), context.getExplicit(charged));
        assertEquals(5, context.increment(stacks, 3), "counting starts from the stored value, not the default");

        context.set(stacks, 9);
        assertEquals(Optional.of(9), context.getExplicit(stacks));
    }

    @Test
    void executionValuesAreSetReadAndRemoved() {
        final InteractionContext context = new InteractionContext();

        assertNull(context.getOrNull(NOTE));
        assertEquals(0.5, context.getOrDefault(CHARGE, 0.5));
        context.set(CHARGE, 0.75);
        context.set(NOTE, "full");

        assertEquals(0.75, context.getOrNull(CHARGE));
        assertEquals(Optional.of("full"), context.getExplicit(NOTE));
        assertEquals(Optional.of("full"), context.remove(NOTE));
        assertEquals(Optional.empty(), context.remove(NOTE));
        assertFalse(context.has(NOTE));
    }

    @Test
    void startingAnExecutionClearsTheLastOneButKeepsTheChain() {
        final InteractionContext context = new InteractionContext();
        context.set(TARGET, "zombie");
        context.set(CHARGE, 1.0);

        context.startExecution();

        assertTrue(context.has(InteractionContext.INTERACTION_START_TIME));
        assertFalse(context.has(CHARGE));
        assertTrue(context.has(TARGET));

        context.clearExecution();
        assertFalse(context.has(InteractionContext.INTERACTION_START_TIME));
    }

    @Test
    void resettingStartsAFreshChainAndClearingEmptiesEverything() {
        final InteractionContext context = new InteractionContext();
        context.set(TARGET, "zombie");
        context.set(CHARGE, 1.0);

        context.resetChain();
        assertFalse(context.has(TARGET));
        assertTrue(context.has(CHARGE), "the execution is untouched");
        assertTrue(context.has(InteractionContext.CHAIN_START_TIME));

        context.set(TARGET, "zombie");
        context.reset();
        assertFalse(context.has(TARGET));
        assertFalse(context.has(CHARGE));
        assertTrue(context.has(InteractionContext.CHAIN_START_TIME));

        context.clear();
        assertFalse(context.has(InteractionContext.CHAIN_START_TIME));
    }

    @Test
    void aCopyCarriesBothScopesAndThenGoesItsOwnWay() {
        final InteractionContext context = new InteractionContext();
        context.set(TARGET, "zombie");
        context.set(CHARGE, 1.0);
        final long started = context.get(InteractionContext.CHAIN_START_TIME).orElseThrow();

        final InteractionContext copy = context.copy();
        copy.set(TARGET, "skeleton");

        assertNotSame(context, copy);
        assertEquals(started, copy.get(InteractionContext.CHAIN_START_TIME).orElseThrow());
        assertEquals(1.0, copy.getOrNull(CHARGE));
        assertEquals("zombie", context.getOrNull(TARGET));
    }

    @Test
    void keysAreEqualByNameAndOfferEveryKindOfDefault() {
        assertEquals(ChainKey.of("combo"), COMBO);
        assertEquals(COMBO.hashCode(), ChainKey.of("combo").hashCode());
        assertNotEquals(COMBO, ChainKey.of("other"));
        assertNotEquals(COMBO, (Object) "combo");
        assertEquals("ChainKey{combo}", COMBO.toString());
        assertEquals("combo", COMBO.getName());
        assertFalse(COMBO.hasDefault());
        assertNull(COMBO.getDefault());

        assertEquals("x", ChainKey.of("a", "x").getDefault());
        assertEquals("y", ChainKey.of("b", () -> "y").getDefault());
        final ChainKey<Set<String>> hits = ChainKey.ofSet("hits");
        assertNotSame(hits.getDefault(), hits.getDefault(), "each chain gets a set of its own");
        assertEquals(7L, ChainKey.ofLong("c", 7).getDefault());
        assertNull(ChainKey.ofLong("d").getDefault());
        assertEquals(1.5, ChainKey.ofDouble("e", 1.5).getDefault());
        assertNull(ChainKey.ofDouble("f").getDefault());
        assertEquals(false, ChainKey.ofBoolean("g", false).getDefault());
        assertNull(ChainKey.ofBoolean("h").getDefault());
        assertNull(ChainKey.ofInt("i").getDefault());

        assertEquals(ExecutionKey.of("note"), NOTE);
        assertEquals("x", ExecutionKey.of("a", "x").getDefault());
        assertEquals("y", ExecutionKey.of("b", () -> "y").getDefault());
        assertTrue(ExecutionKey.<String>ofSet("hits").getDefault().isEmpty());
        assertEquals(7L, ExecutionKey.ofLong("c", 7).getDefault());
        assertNull(ExecutionKey.ofLong("d").getDefault());
        assertEquals(2, ExecutionKey.ofInt("e", 2).getDefault());
        assertNull(ExecutionKey.ofInt("f").getDefault());
        assertEquals(1.5, ExecutionKey.ofDouble("g", 1.5).getDefault());
        assertNull(ExecutionKey.ofBoolean("h").getDefault());
    }
}
