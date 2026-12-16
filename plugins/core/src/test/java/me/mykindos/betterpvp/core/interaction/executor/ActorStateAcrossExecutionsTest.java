package me.mykindos.betterpvp.core.interaction.executor;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteraction;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionKey;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * An interaction keeps a stack count in the actor scope, the way a stacking passive would, with no map of its own:
 * each execution sees what the previous one stored for the same actor, and no other actor's count.
 */
class ActorStateAcrossExecutionsTest {

    private static final ActorKey<Integer> HITS = ActorKey.of("test:hits");

    private final Map<ActiveInteractionKey, ActiveInteraction> active = new HashMap<>();
    private final ItemInstance item = mock(ItemInstance.class);
    private final ItemStack stack = mock(ItemStack.class);
    private final List<Integer> seen = new ArrayList<>();
    private ActorStateStore store;
    private InteractionExecutor executor;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        // Each execution fires pre- and post-execute events
        MockBukkit.mock();
        final Constructor<InteractionStateManager> stateConstructor = InteractionStateManager.class
                .getDeclaredConstructor(ClientManager.class, EnergyService.class, EffectManager.class);
        stateConstructor.setAccessible(true);
        final InteractionStateManager states = stateConstructor.newInstance(mock(ClientManager.class),
                mock(EnergyService.class), mock(EffectManager.class));
        executor = new InteractionExecutor(mock(ClientManager.class), mock(EnergyService.class), mock(EffectManager.class),
                new InputRouter(states), new ExecutionPipeline(), new ResultHandler(states));
        final Constructor<ActorStateStore> storeConstructor = ActorStateStore.class.getDeclaredConstructor();
        storeConstructor.setAccessible(true);
        store = storeConstructor.newInstance();

        final InteractionChain chain = new InteractionChain();
        chain.addRoot(new InteractionChainNode(InteractionInputs.LEFT_CLICK, new CountsHits(), Timing.ZERO, Timing.ZERO,
                InputCount.ONE));
        final InteractionContainerComponent container = mock(InteractionContainerComponent.class);
        when(container.getChain()).thenReturn(chain);
        when(item.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.of(container));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aValueStoredInOneExecutionIsThereOnTheNextForTheSameActorOnly() {
        final LivingEntity first = entity();
        final LivingEntity second = entity();

        hit(first);
        hit(first);
        hit(second);

        assertEquals(List.of(1, 2, 1), seen, "each actor counts its own hits across executions");
        assertEquals(Optional.of(2), store.get(first.getUniqueId(), HITS));
        assertEquals(Optional.of(1), store.get(second.getUniqueId(), HITS));
    }

    private void hit(LivingEntity entity) {
        assertTrue(executor.processInput(entity, InteractionInputs.LEFT_CLICK, item, stack, active));
    }

    private static LivingEntity entity() {
        final LivingEntity entity = mock(LivingEntity.class);
        when(entity.getUniqueId()).thenReturn(UUID.randomUUID());
        when(entity.isValid()).thenReturn(true);
        return entity;
    }

    private final class CountsHits extends AbstractInteraction {

        private CountsHits() {
            super("counts_hits");
        }

        @Override
        protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                        @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            seen.add(store.update(actor, HITS, 0, hits -> hits + 1));
            return InteractionResult.Success.ADVANCE;
        }
    }
}
