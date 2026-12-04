package me.mykindos.betterpvp.core.interaction.listener;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.source.ActorChainProvider;
import me.mykindos.betterpvp.core.interaction.source.ActorChainRegistry;
import me.mykindos.betterpvp.core.interaction.source.InteractionDispatcher;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventPriority;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Damage inputs at a listener priority go to the damager's and the damagee's own chains, so a skill ported off a
 * listener keeps the place it had among the other damage listeners.
 */
class EarlyDamageInputListenerTest {

    private final InteractionDispatcher dispatcher = mock(InteractionDispatcher.class);
    private final ActorChainRegistry registry = new ActorChainRegistry();
    private final EarlyDamageInputListener listener = new EarlyDamageInputListener(dispatcher, registry);
    private final LivingEntity damager = mock(LivingEntity.class);
    private final LivingEntity damagee = mock(LivingEntity.class);

    @Test
    void firesDealtAndTakenAtTheListenersPriority() {
        registry.register(mock(ActorChainProvider.class));
        final DamageEvent event = event(false);

        listener.fire(event, EventPriority.NORMAL);

        verify(dispatcher).dispatchToActorChains(eq(damager), eq(EarlyDamageInputs.DAMAGE_DEALT_NORMAL), any(), any());
        verify(dispatcher).dispatchToActorChains(eq(damagee), eq(EarlyDamageInputs.DAMAGE_TAKEN_NORMAL), any(), any());
    }

    @Test
    void aHitCancelledForTheDamagerIsNotTakenByTheDamagee() {
        registry.register(mock(ActorChainProvider.class));
        final DamageEvent event = event(true);

        listener.fire(event, EventPriority.HIGH);

        verify(dispatcher).dispatchToActorChains(eq(damager), eq(EarlyDamageInputs.DAMAGE_DEALT_HIGH), any(), any());
        verify(dispatcher, never()).dispatchToActorChains(eq(damagee), any(), any(), any());
    }

    @Test
    void withoutActorChainsNothingIsDispatched() {
        listener.fire(event(false), EventPriority.LOW);

        verifyNoInteractions(dispatcher);
    }

    @Test
    void everyPriorityHasItsOwnInputsAndAllAllowSeveralRoots() {
        for (EventPriority priority : new EventPriority[]{EventPriority.LOW, EventPriority.NORMAL, EventPriority.HIGH,
                EventPriority.HIGHEST}) {
            final EarlyDamageInputs dealt = EarlyDamageInputs.of(true, priority);
            final EarlyDamageInputs taken = EarlyDamageInputs.of(false, priority);
            assertEquals(priority, dealt.getPriority());
            assertTrue(dealt.isDealt());
            assertTrue(dealt.allowsMultipleRoots() && taken.allowsMultipleRoots());
        }
    }

    private DamageEvent event(boolean cancelledAfterDealt) {
        final DamageEvent event = mock(DamageEvent.class);
        when(event.getDamager()).thenReturn(damager);
        when(event.isDamageeLiving()).thenReturn(true);
        when(event.getLivingDamagee()).thenReturn(damagee);
        when(event.isCancelled()).thenReturn(cancelledAfterDealt);
        return event;
    }
}
