package me.mykindos.betterpvp.core.interaction.tracker;

import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.event.InteractionChainCompleteEvent;
import me.mykindos.betterpvp.core.interaction.event.InteractionChainTimeoutEvent;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.executor.ResultHandler;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.InteractionState;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.Bukkit;
import org.bukkit.Material;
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
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Interactions that keep running after their input: each tick, how they finish, and how they time out. */
class ActiveInteractionTrackerTest {

    private final InteractionExecutor executor = mock(InteractionExecutor.class);
    private final ResultHandler results = mock(ResultHandler.class);
    private final InteractionActor actor = mock(InteractionActor.class);
    private final InteractionState state = mock(InteractionState.class);
    private final InteractionChain chain = new InteractionChain();
    private final InteractionContext context = new InteractionContext();
    private final ActiveInteractionTracker tracker = new ActiveInteractionTracker(executor, mock(InteractionStateManager.class));
    private ServerMock server;
    private Zombie zombie;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        zombie = server.addSimpleWorld("world").spawn(server.getWorld("world").getSpawnLocation(), Zombie.class);
        when(executor.createActor(any(LivingEntity.class))).thenReturn(actor);
        when(executor.getResultHandler()).thenReturn(results);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aRunningInteractionTicksOnItsIntervalUntilItFinishesAndThenAdvances() {
        final Scripted channel = new Scripted(new InteractionResult.Running(60_000, 3, false), InteractionResult.Success.ADVANCE);
        final InteractionChainNode node = node(channel);
        context.set(InputMeta.FIRST_RUN, true);
        start(zombie, node, 60_000, 1, false, 0);

        tracker.tickActiveInteractions();
        assertEquals(1, channel.runs);
        assertFalse(context.has(InputMeta.FIRST_RUN), "only the run from the input itself is the first");
        assertTrue(tracker.isRunning(key(zombie, node)));

        server.getScheduler().performTicks(2);
        tracker.tickActiveInteractions();
        assertEquals(1, channel.runs, "it asked to wait three ticks between runs");

        server.getScheduler().performTicks(1);
        tracker.tickActiveInteractions();
        assertEquals(2, channel.runs);
        assertFalse(tracker.isRunning(key(zombie, node)));
        assertEquals(List.of(InteractionResult.Success.ADVANCE), channel.finished);
        verify(results).executeFollowUps(actor, node, context, InteractionResult.Success.ADVANCE, null, null);
        verify(results).advanceChain(same(zombie), same(actor), same(node), same(state), same(chain), same(context),
                eq(null), eq(null), eq(7L), any());
    }

    @Test
    void theRunBeforeTheTimeLimitIsMarkedTheLastAndTheMarkIsClearedAfter() {
        final Scripted channel = new Scripted(InteractionResult.Success.NO_ADVANCE);
        start(zombie, node(channel), 40, 1, false, 0);

        tracker.tickActiveInteractions();

        assertEquals(List.of(true), channel.lastRuns);
        assertFalse(context.has(InputMeta.LAST_RUN));
    }

    @Test
    void finishingWithoutAdvancingEndsTheChainAndUsesUpTheItem() {
        final Scripted eat = new Scripted(InteractionResult.Success.NO_ADVANCE);
        eat.setConsumesItem(true);
        zombie.getEquipment().setItemInMainHand(new ItemStack(Material.APPLE, 2));
        start(zombie, node(eat), 60_000, 1, false, 0);

        tracker.tickActiveInteractions();

        assertEquals(1, zombie.getEquipment().getItemInMainHand().getAmount());
        verify(results).recordChainCompletion(zombie.getUniqueId(), state);
        verify(state).reset();
        verify(results, never()).advanceChain(any(), any(), any(), any(), any(), any(), any(), any(), anyLong(), any());
    }

    @Test
    void failingPartWayEndsTheChain() {
        final InteractionResult.Fail fail = new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        final Scripted channel = new Scripted(fail);
        start(zombie, node(channel), 60_000, 1, false, 0);

        tracker.tickActiveInteractions();

        assertEquals(List.of(fail), channel.finished);
        verify(results).recordChainCompletion(zombie.getUniqueId(), state);
        verify(state).reset();
    }

    @Test
    void aGracefulTimeoutCountsAsSuccessAndOpensTheFollowUps() {
        final PlayerMock player = server.addPlayer();
        final Scripted draw = new Scripted();
        draw.setConsumesItem(true);
        player.getInventory().setItemInMainHand(new ItemStack(Material.ARROW, 3));
        final InteractionChainNode node = node(draw);
        node.addChild(node(new Scripted()));
        start(player, node, 0, 1, true, 1_000);

        tracker.tickActiveInteractions();

        assertEquals(List.of(InteractionResult.Success.ADVANCE), draw.finished);
        assertEquals(0, draw.runs, "a timed-out interaction does not run again");
        assertEquals(2, player.getInventory().getItemInMainHand().getAmount());
        assertTrue(fired(InteractionChainCompleteEvent.class));
        verify(state).advanceTo(node);
        verify(state, never()).reset();
        assertFalse(tracker.isRunning(key(player, node)));
    }

    @Test
    void aGracefulTimeoutAtTheEndOfTheChainCompletesIt() {
        final Scripted draw = new Scripted();
        start(zombie, node(draw), 0, 1, true, 1_000);

        tracker.tickActiveInteractions();

        verify(results).recordChainCompletion(zombie.getUniqueId(), state);
        verify(state).reset();
    }

    @Test
    void aHardTimeoutFailsTheInteraction() {
        final Scripted channel = new Scripted();
        final InteractionChainNode node = node(channel);
        start(zombie, node, 0, 1, false, 1_000);

        tracker.tickActiveInteractions();

        assertEquals(List.of(new InteractionResult.Fail(InteractionResult.FailReason.TIMEOUT)), channel.finished);
        assertTrue(fired(InteractionChainTimeoutEvent.class));
        verify(results).executeFollowUps(actor, node, context, channel.finished.getFirst(), null, null);
        verify(state).reset();
    }

    @Test
    void anActorThatDiedHasItsInteractionCancelled() {
        final Scripted channel = new Scripted(InteractionResult.Success.ADVANCE);
        start(zombie, node(channel), 60_000, 1, false, 0);
        zombie.setHealth(0);

        tracker.tickActiveInteractions();

        assertEquals(0, channel.runs);
        assertEquals(List.of(new InteractionResult.Fail(InteractionResult.FailReason.CANCELLED, "Entity invalid")),
                channel.finished);
        verify(results).recordChainCompletion(zombie.getUniqueId(), state);
        verify(state).reset();
        assertTrue(tracker.getActiveInteractions().isEmpty());
    }

    @Test
    void anActorThatIsGoneIsDroppedQuietly() {
        final Scripted channel = new Scripted(InteractionResult.Success.ADVANCE);
        final UUID nobody = UUID.randomUUID();
        final InteractionChainNode node = node(channel);
        tracker.getActiveInteractions().put(new ActiveInteractionKey(nobody, node), active(nobody, node, 60_000, 1, false, 0));

        tracker.tickActiveInteractions();

        assertTrue(tracker.getActiveInteractions().isEmpty());
        assertEquals(0, channel.runs);
        verifyNoInteractions(results);
    }

    @Test
    void removingAnActorDropsOnlyItsInteractions() {
        final InteractionChainNode node = node(new Scripted());
        start(zombie, node, 60_000, 1, false, 0);
        final UUID other = UUID.randomUUID();
        tracker.getActiveInteractions().put(new ActiveInteractionKey(other, node), active(other, node, 60_000, 1, false, 0));

        tracker.removeActor(zombie.getUniqueId());

        assertFalse(tracker.isRunning(key(zombie, node)));
        assertTrue(tracker.isRunning(new ActiveInteractionKey(other, node)));
    }

    private void start(LivingEntity entity, InteractionChainNode node, long maxRuntime, int interval, boolean graceful,
                       long startedAgo) {
        tracker.getActiveInteractions().put(key(entity, node),
                active(entity.getUniqueId(), node, maxRuntime, interval, graceful, startedAgo));
    }

    private ActiveInteraction active(UUID actorId, InteractionChainNode node, long maxRuntime, int interval,
                                     boolean graceful, long startedAgo) {
        return new ActiveInteraction(actorId, actor, node.getInteraction(), node, state, chain, context, null, null,
                InteractionInputs.RIGHT_CLICK, 7L, System.currentTimeMillis() - startedAgo,
                Bukkit.getCurrentTick() - interval, interval, maxRuntime, graceful);
    }

    private boolean fired(Class<?> type) {
        return server.getPluginManager().getFiredEvents().anyMatch(type::isInstance);
    }

    private static ActiveInteractionKey key(LivingEntity entity, InteractionChainNode node) {
        return new ActiveInteractionKey(entity.getUniqueId(), node);
    }

    private static InteractionChainNode node(Scripted interaction) {
        return new InteractionChainNode(InteractionInputs.RIGHT_CLICK, interaction, Timing.ZERO, Timing.ZERO, InputCount.ONE);
    }

    /** Answers each run with the next scripted result, and notes how it was run and how it finished. */
    private static final class Scripted extends AbstractInteraction {

        private final Deque<InteractionResult> script;
        private final List<Boolean> lastRuns = new ArrayList<>();
        private final List<InteractionResult> finished = new ArrayList<>();
        private int runs;

        private Scripted(InteractionResult... script) {
            super("scripted");
            this.script = new ArrayDeque<>(List.of(script));
        }

        @Override
        protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                        @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            runs++;
            lastRuns.add(context.has(InputMeta.LAST_RUN));
            return script.isEmpty() ? InteractionResult.Success.ADVANCE : script.pop();
        }

        @Override
        public void then(@NotNull InteractionActor actor, @NotNull InteractionContext context, @NotNull InteractionResult result,
                         @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            finished.add(result);
        }
    }
}
