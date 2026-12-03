package me.mykindos.betterpvp.core.interaction.tracker;

import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.Interaction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.condition.ConditionResult;
import me.mykindos.betterpvp.core.interaction.condition.InteractionCondition;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.executor.ResultHandler;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.InteractionState;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Start conditions gate only the run an input started; sustain conditions end a running interaction when they stop holding. */
class StartAndSustainConditionsTest {

    private static final InteractionResult.Running CHANNEL = new InteractionResult.Running(60_000, 1, false);

    private final InteractionExecutor executor = mock(InteractionExecutor.class);
    private final InteractionActor actor = mock(InteractionActor.class);
    private final InteractionChain chain = new InteractionChain();
    private final InteractionState state = new InteractionState();
    private final InteractionContext context = state.getContext();
    private final ActiveInteractionTracker tracker = new ActiveInteractionTracker(executor, mock(InteractionStateManager.class));
    private ServerMock server;
    private Zombie zombie;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        zombie = server.addSimpleWorld("world").spawn(server.getWorld("world").getSpawnLocation(), Zombie.class);
        when(executor.createActor(any(LivingEntity.class))).thenReturn(actor);
        when(executor.getResultHandler()).thenReturn(mock(ResultHandler.class));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aStartConditionRunsOnceForAnInteractionThatKeepsRunning() {
        final AtomicInteger startChecks = new AtomicInteger();
        final AtomicInteger sustainChecks = new AtomicInteger();
        final Channel channel = new Channel();
        channel.start(counting(startChecks, () -> true));
        channel.sustain(counting(sustainChecks, () -> true));
        final InteractionChainNode node = node(channel);

        assertEquals(CHANNEL, firstRun(channel));
        start(node);
        for (int tick = 0; tick < 4; tick++) {
            server.getScheduler().performTicks(1);
            tracker.tickActiveInteractions();
        }

        assertEquals(1, startChecks.get(), "the start gate belongs to the use, not to each tick");
        assertEquals(4, sustainChecks.get(), "sustain conditions are checked on every later tick");
        assertEquals(5, channel.runs);
        assertTrue(tracker.isRunning(key(node)));
    }

    @Test
    void aFailingStartConditionStopsTheInteractionFromStarting() {
        final AtomicBoolean sustainChecked = new AtomicBoolean();
        final Channel channel = new Channel();
        channel.start((a, c) -> ConditionResult.fail("silenced"));
        channel.sustain((a, c) -> {
            sustainChecked.set(true);
            return ConditionResult.success();
        });

        final InteractionResult result = firstRun(channel);

        assertEquals(new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS, "silenced"), result);
        assertEquals(0, channel.runs);
        assertFalse(sustainChecked.get(), "sustain conditions do not gate the first run");
    }

    @Test
    void aFailingSustainConditionEndsTheRunningInteractionOnTheNextTickAndReleasesTheChain() {
        final AtomicBoolean stunned = new AtomicBoolean();
        final Channel channel = new Channel();
        channel.sustain((a, c) -> stunned.get() ? ConditionResult.fail("stunned") : ConditionResult.success());
        final InteractionChainNode node = node(channel);

        firstRun(channel);
        state.advanceTo(node);
        start(node);
        server.getScheduler().performTicks(1);
        tracker.tickActiveInteractions();
        assertTrue(tracker.isRunning(key(node)));

        stunned.set(true);
        server.getScheduler().performTicks(1);
        tracker.tickActiveInteractions();

        assertFalse(tracker.isRunning(key(node)));
        assertEquals(2, channel.runs, "the interrupted tick does not run the interaction");
        assertEquals(List.of(new InteractionResult.Fail(InteractionResult.FailReason.INTERRUPTED, "stunned")), channel.finished);
        assertFalse(state.isInChain(), "the chain is released and accepts a new input");

        // A new use starts cleanly once the condition holds again
        stunned.set(false);
        assertEquals(CHANNEL, firstRun(channel));
    }

    @Test
    void ordinaryConditionsStillRunOnEveryTickAsBefore() {
        final AtomicInteger checks = new AtomicInteger();
        final AtomicBoolean allowed = new AtomicBoolean(true);
        final Channel channel = new Channel();
        channel.always(counting(checks, allowed::get));
        final InteractionChainNode node = node(channel);

        firstRun(channel);
        start(node);
        server.getScheduler().performTicks(1);
        tracker.tickActiveInteractions();
        assertEquals(2, checks.get());

        allowed.set(false);
        server.getScheduler().performTicks(1);
        tracker.tickActiveInteractions();

        assertEquals(3, checks.get());
        assertFalse(tracker.isRunning(key(node)));
        assertInstanceOf(InteractionResult.Fail.class, channel.finished.getFirst());
        assertEquals(InteractionResult.FailReason.CONDITIONS, ((InteractionResult.Fail) channel.finished.getFirst()).reason());
    }

    @Test
    void interactionsThatDoNotOptInHaveNoStartOrSustainConditions() {
        final Interaction plain = new Interaction() {
            @Override
            public @NotNull String getName() {
                return "plain";
            }

            @Override
            public @NotNull List<InteractionCondition> getConditions() {
                return List.of();
            }

            @Override
            public @NotNull InteractionResult execute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                      @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
                return InteractionResult.Success.ADVANCE;
            }
        };

        assertTrue(plain.getStartConditions().isEmpty());
        assertTrue(plain.getSustainConditions().isEmpty());
        assertTrue(new Channel().getStartConditions().isEmpty());
        assertTrue(new Channel().getSustainConditions().isEmpty());
    }

    /** The run an input starts, the way the pipeline sets it up. */
    private InteractionResult firstRun(Interaction interaction) {
        context.startExecution();
        context.set(InputMeta.FIRST_RUN, true);
        final InteractionResult result = interaction.execute(actor, context, null, null);
        context.remove(InputMeta.FIRST_RUN);
        return result;
    }

    private void start(InteractionChainNode node) {
        tracker.getActiveInteractions().put(key(node), new ActiveInteraction(zombie.getUniqueId(), actor, node.getInteraction(),
                node, state, chain, context, null, null, InteractionInputs.RIGHT_CLICK, 7L, System.currentTimeMillis(),
                Bukkit.getCurrentTick(), 1, 60_000, false));
    }

    private ActiveInteractionKey key(InteractionChainNode node) {
        return new ActiveInteractionKey(zombie.getUniqueId(), node);
    }

    private static InteractionChainNode node(Interaction interaction) {
        return new InteractionChainNode(InteractionInputs.RIGHT_CLICK, interaction, Timing.ZERO, Timing.ZERO, InputCount.ONE);
    }

    private static InteractionCondition counting(AtomicInteger counter, java.util.function.BooleanSupplier passes) {
        return (a, c) -> {
            counter.incrementAndGet();
            return passes.getAsBoolean() ? ConditionResult.success() : ConditionResult.fail();
        };
    }

    /** Keeps running until it is stopped, and notes how it finished. */
    private static final class Channel extends AbstractInteraction {

        private final List<InteractionResult> finished = new ArrayList<>();
        private int runs;

        private Channel() {
            super("channel");
        }

        void always(InteractionCondition condition) {
            addCondition(condition);
        }

        void start(InteractionCondition condition) {
            addStartCondition(condition);
        }

        void sustain(InteractionCondition condition) {
            addSustainCondition(condition);
        }

        @Override
        protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                        @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            runs++;
            return CHANNEL;
        }

        @Override
        public void then(@NotNull InteractionActor actor, @NotNull InteractionContext context, @NotNull InteractionResult result,
                         @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            finished.add(result);
        }
    }
}
