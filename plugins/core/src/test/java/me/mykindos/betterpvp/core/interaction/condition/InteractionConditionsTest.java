package me.mykindos.betterpvp.core.interaction.condition;

import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.junit.jupiter.api.Test;

import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The stock conditions an interaction can require, and how conditions combine. */
class InteractionConditionsTest {

    private final InteractionContext context = new InteractionContext();

    @Test
    void eachStateConditionPassesOnlyInItsState() {
        assertPair(InteractionConditions.ON_GROUND, InteractionConditions.IN_AIR,
                actor -> when(actor.isOnGround()).thenReturn(true),
                "You must be in the air.", "You must be on the ground.");
        assertPair(InteractionConditions.IN_LIQUID, InteractionConditions.NOT_IN_LIQUID,
                actor -> when(actor.isInLiquid()).thenReturn(true),
                "You cannot use this in water or lava.", "You must be in water or lava.");
        assertPair(InteractionConditions.SNEAKING, InteractionConditions.NOT_SNEAKING,
                actor -> when(actor.isSneaking()).thenReturn(true),
                "You cannot be sneaking.", "You must be sneaking.");
    }

    @Test
    void sprintingAndValidityMustHold() {
        final InteractionActor sprinting = mock(InteractionActor.class);
        when(sprinting.isSprinting()).thenReturn(true);
        when(sprinting.isValid()).thenReturn(true);
        final InteractionActor still = mock(InteractionActor.class);

        assertTrue(InteractionConditions.SPRINTING.check(sprinting, context).passed());
        assertEquals("You must be sprinting.", InteractionConditions.SPRINTING.check(still, context).failureMessage());
        assertTrue(InteractionConditions.VALID_ACTOR.check(sprinting, context).passed());
        assertEquals("Invalid actor.", InteractionConditions.VALID_ACTOR.check(still, context).failureMessage());
    }

    @Test
    void silenceAndStunBlockTheInteraction() {
        final InteractionActor free = mock(InteractionActor.class);
        final InteractionActor silenced = mock(InteractionActor.class);
        when(silenced.isSilenced()).thenReturn(true);
        final InteractionActor stunned = mock(InteractionActor.class);
        when(stunned.isStunned()).thenReturn(true);

        assertTrue(InteractionConditions.NOT_SILENCED.check(free, context).passed());
        assertTrue(InteractionConditions.NOT_STUNNED.check(free, context).passed());
        assertEquals("You are silenced.", InteractionConditions.NOT_SILENCED.check(silenced, context).failureMessage());
        assertEquals("You are stunned.", InteractionConditions.NOT_STUNNED.check(stunned, context).failureMessage());
    }

    @Test
    void energyAlwaysAndNeverDoWhatTheySay() {
        final InteractionActor actor = mock(InteractionActor.class);
        when(actor.hasEnergy(20)).thenReturn(true);

        assertTrue(InteractionConditions.hasEnergy(20).check(actor, context).passed());
        assertEquals("Not enough energy.", InteractionConditions.hasEnergy(50).check(actor, context).failureMessage());
        assertTrue(InteractionConditions.always().check(actor, context).passed());
        assertEquals("Not now.", InteractionConditions.never("Not now.").check(actor, context).failureMessage());
    }

    @Test
    void conditionsCombineAndTheFirstFailureIsTheOneReported() {
        final InteractionActor actor = mock(InteractionActor.class);
        final InteractionCondition pass = InteractionConditions.always();
        final InteractionCondition first = InteractionConditions.never("first");
        final InteractionCondition second = InteractionConditions.never("second");

        assertTrue(pass.and(pass).check(actor, context).passed());
        assertEquals("first", first.and(second).check(actor, context).failureMessage());
        assertEquals("second", pass.and(second).check(actor, context).failureMessage());
        assertTrue(first.or(pass).check(actor, context).passed());
        assertTrue(pass.or(first).check(actor, context).passed());
        assertEquals("second", first.or(second).check(actor, context).failureMessage());

        final ConditionResult negated = pass.negate().check(actor, context);
        assertFalse(negated.passed());
        assertNull(negated.failureMessage());
        assertTrue(first.negate().check(actor, context).passed());
    }

    /** The first condition passes for an actor in the state and the second for one out of it, each failing otherwise. */
    private void assertPair(InteractionCondition whenSet, InteractionCondition whenUnset, Consumer<InteractionActor> set,
                            String unsetFailsWith, String setFailsWith) {
        final InteractionActor inState = mock(InteractionActor.class);
        set.accept(inState);
        final InteractionActor outOfState = mock(InteractionActor.class);

        assertTrue(whenSet.check(inState, context).passed());
        assertEquals(setFailsWith, whenSet.check(outOfState, context).failureMessage());
        assertTrue(whenUnset.check(outOfState, context).passed());
        assertEquals(unsetFailsWith, whenUnset.check(inState, context).failureMessage());
    }
}
