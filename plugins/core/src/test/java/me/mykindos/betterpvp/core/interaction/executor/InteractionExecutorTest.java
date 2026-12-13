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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * How inputs drive an item's interaction chain: a root starts it, a follow-up input continues it while the window is
 * open, a root waits out its minimum delay, and a follow-up needing several presses runs on the last one.
 */
class InteractionExecutorTest {

    private final List<String> ran = new ArrayList<>();
    private final Map<ActiveInteractionKey, ActiveInteraction> active = new HashMap<>();
    private final LivingEntity entity = mock(LivingEntity.class);
    private final ItemInstance item = mock(ItemInstance.class);
    private final ItemStack stack = mock(ItemStack.class);
    private InteractionStateManager states;
    private InteractionExecutor executor;
    private InteractionChain chain;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        // Each execution fires pre- and post-execute events
        MockBukkit.mock();
        when(entity.getUniqueId()).thenReturn(UUID.randomUUID());
        when(entity.isValid()).thenReturn(true);
        final Constructor<InteractionStateManager> stateConstructor = InteractionStateManager.class
                .getDeclaredConstructor(ClientManager.class, EnergyService.class, EffectManager.class);
        stateConstructor.setAccessible(true);
        states = stateConstructor.newInstance(mock(ClientManager.class), mock(EnergyService.class), mock(EffectManager.class));
        final InputRouter router = new InputRouter(states);
        executor = new InteractionExecutor(mock(ClientManager.class), mock(EnergyService.class), mock(EffectManager.class),
                router, new ExecutionPipeline(), new ResultHandler(states));
        chain = new InteractionChain();
        final InteractionContainerComponent container = mock(InteractionContainerComponent.class);
        when(container.getChain()).thenReturn(chain);
        when(item.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.of(container));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aRootInputRunsItsInteractionAndAnotherInputDoesNot() {
        chain.addRoot(node(InteractionInputs.LEFT_CLICK, "slash", Timing.ZERO, Timing.ZERO, InputCount.ONE));

        assertFalse(press(InteractionInputs.RIGHT_CLICK));
        assertTrue(press(InteractionInputs.LEFT_CLICK));

        assertEquals(List.of("slash"), ran);
    }

    @Test
    void aFollowUpRunsOnlyAfterItsRoot() {
        final InteractionChainNode slash = node(InteractionInputs.LEFT_CLICK, "slash", Timing.ZERO, Timing.ZERO, InputCount.ONE);
        slash.addChild(node(InteractionInputs.RIGHT_CLICK, "finisher", Timing.seconds(5), Timing.ZERO, InputCount.ONE));
        chain.addRoot(slash);

        assertFalse(press(InteractionInputs.RIGHT_CLICK), "a follow-up alone starts nothing");
        press(InteractionInputs.LEFT_CLICK);
        press(InteractionInputs.RIGHT_CLICK);

        assertEquals(List.of("slash", "finisher"), ran);
    }

    @Test
    void aRootWaitsOutItsMinimumDelayBeforeStartingAgain() {
        chain.addRoot(node(InteractionInputs.LEFT_CLICK, "slam", Timing.ZERO, Timing.seconds(60), InputCount.ONE));

        press(InteractionInputs.LEFT_CLICK);
        assertTrue(press(InteractionInputs.LEFT_CLICK), "the press is still taken");

        assertEquals(List.of("slam"), ran);
    }

    @Test
    void aFollowUpNeedingSeveralPressesRunsOnTheLastOne() {
        final InteractionChainNode charge = node(InteractionInputs.LEFT_CLICK, "charge", Timing.ZERO, Timing.ZERO, InputCount.ONE);
        charge.addChild(node(InteractionInputs.RIGHT_CLICK, "release", Timing.seconds(5), Timing.ZERO, InputCount.of(2)));
        chain.addRoot(charge);

        press(InteractionInputs.LEFT_CLICK);
        press(InteractionInputs.RIGHT_CLICK);
        assertEquals(List.of("charge"), ran);

        press(InteractionInputs.RIGHT_CLICK);
        assertEquals(List.of("charge", "release"), ran);
    }

    @Test
    void anItemWithoutInteractionsTakesNoInput() {
        when(item.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.empty());

        assertFalse(press(InteractionInputs.LEFT_CLICK));
    }

    @Test
    void forgettingAnActorDropsTheChainItWasPartWayThrough() {
        final InteractionChainNode slash = node(InteractionInputs.LEFT_CLICK, "slash", Timing.ZERO, Timing.ZERO, InputCount.ONE);
        slash.addChild(node(InteractionInputs.RIGHT_CLICK, "finisher", Timing.seconds(5), Timing.ZERO, InputCount.ONE));
        chain.addRoot(slash);
        press(InteractionInputs.LEFT_CLICK);

        states.removeActor(entity.getUniqueId());
        press(InteractionInputs.RIGHT_CLICK);

        assertEquals(List.of("slash"), ran);
    }

    @Test
    void aRunningInteractionIsHeldActiveSoItCannotStartTwice() {
        chain.addRoot(node(InteractionInputs.LEFT_CLICK, "channel", Timing.ZERO, Timing.ZERO, InputCount.ONE,
                new InteractionResult.Running(10_000, 1, false)));

        press(InteractionInputs.LEFT_CLICK);
        assertFalse(active.isEmpty(), "held while it runs");
        assertFalse(press(InteractionInputs.LEFT_CLICK));

        assertEquals(List.of("channel"), ran);
    }

    @Test
    void aRootThatFailsOpensNoFollowUps() {
        final InteractionChainNode slash = node(InteractionInputs.LEFT_CLICK, "slash", Timing.ZERO, Timing.ZERO, InputCount.ONE,
                new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS, null));
        slash.addChild(node(InteractionInputs.RIGHT_CLICK, "finisher", Timing.seconds(5), Timing.ZERO, InputCount.ONE));
        chain.addRoot(slash);

        press(InteractionInputs.LEFT_CLICK);
        press(InteractionInputs.RIGHT_CLICK);

        assertEquals(List.of("slash"), ran);
    }

    @Test
    void anOpenChainClosesOnceItsFollowUpWindowPasses() throws InterruptedException {
        final InteractionChainNode slash = node(InteractionInputs.LEFT_CLICK, "slash", Timing.ZERO, Timing.ZERO, InputCount.ONE);
        slash.addChild(node(InteractionInputs.RIGHT_CLICK, "finisher", Timing.millis(1), Timing.ZERO, InputCount.ONE));
        chain.addRoot(slash);
        press(InteractionInputs.LEFT_CLICK);

        Thread.sleep(20);
        states.tick();
        press(InteractionInputs.RIGHT_CLICK);

        assertEquals(List.of("slash"), ran);
    }

    private boolean press(InteractionInputs input) {
        return executor.processInput(entity, input, item, stack, active);
    }

    private InteractionChainNode node(InteractionInputs input, String name, Timing timeout, Timing minimumDelay,
                                      InputCount count) {
        return node(input, name, timeout, minimumDelay, count, InteractionResult.Success.ADVANCE);
    }

    private InteractionChainNode node(InteractionInputs input, String name, Timing timeout, Timing minimumDelay,
                                      InputCount count, InteractionResult result) {
        return new InteractionChainNode(input, new Recorded(name, result), timeout, minimumDelay, count);
    }

    /** An interaction that notes it ran and answers with the result it was given. */
    private final class Recorded extends AbstractInteraction {

        private final InteractionResult result;

        private Recorded(String name, InteractionResult result) {
            super(name);
            this.result = result;
        }

        @Override
        protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                        @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            ran.add(getName());
            return result;
        }
    }
}
