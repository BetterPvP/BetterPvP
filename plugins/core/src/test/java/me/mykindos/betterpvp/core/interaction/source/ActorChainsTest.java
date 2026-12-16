package me.mykindos.betterpvp.core.interaction.source;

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
import me.mykindos.betterpvp.core.interaction.executor.ExecutionPipeline;
import me.mykindos.betterpvp.core.interaction.executor.InputRouter;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.executor.ResultHandler;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionKey;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Chains that belong to a player rather than to their item (CLANS-226): who gets them, which chain wins a shared
 * input, that a channel keeps running through repeated inputs, that passives fire whatever is held, and that a
 * cached chain stays the same instance until what it is built from changes.
 */
@DisplayName("Per-player interaction chains")
class ActorChainsTest {

    private static final InteractionResult.Running CHANNEL = new InteractionResult.Running(60_000, 1, false);

    private final List<String> ran = new ArrayList<>();
    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final ActorChainRegistry registry = new ActorChainRegistry();
    private final Map<UUID, List<InteractionChain>> playerChains = new HashMap<>();
    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private InteractionStateManager states;
    private ActiveInteractionTracker tracker;
    private InteractionDispatcher dispatcher;
    private ItemStack wand;
    private InteractionChain wandChain;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        server = MockBukkit.mock();
        alice = server.addPlayer();
        bob = server.addPlayer();

        // The interaction services have package-private constructors, as Dagger builds them
        states = build(InteractionStateManager.class,
                new Class<?>[]{ClientManager.class, EnergyService.class, EffectManager.class},
                mock(ClientManager.class), mock(EnergyService.class), mock(EffectManager.class));
        final InteractionExecutor executor = build(InteractionExecutor.class,
                new Class<?>[]{ClientManager.class, EnergyService.class, EffectManager.class, InputRouter.class,
                        ExecutionPipeline.class, ResultHandler.class},
                mock(ClientManager.class, RETURNS_DEEP_STUBS), mock(EnergyService.class), mock(EffectManager.class),
                build(InputRouter.class, new Class<?>[]{InteractionStateManager.class}, states),
                build(ExecutionPipeline.class, new Class<?>[0]),
                build(ResultHandler.class, new Class<?>[]{InteractionStateManager.class}, states));
        tracker = build(ActiveInteractionTracker.class,
                new Class<?>[]{InteractionExecutor.class, InteractionStateManager.class}, executor, states);
        dispatcher = new InteractionDispatcher(itemFactory, executor, tracker, registry);

        registry.register((actor, item) -> playerChains.getOrDefault(actor.getUniqueId(), List.of()));

        when(itemFactory.fromItemStack(any())).thenReturn(Optional.empty());
        wand = new ItemStack(Material.BLAZE_ROD);
        wandChain = new InteractionChain();
        final InteractionContainerComponent container = mock(InteractionContainerComponent.class);
        when(container.getChain()).thenReturn(wandChain);
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.of(container));
        when(itemFactory.fromItemStack(wand)).thenReturn(Optional.of(instance));
        final BaseItem wandItem = mock(BaseItem.class);
        when(wandItem.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.of(container));
        when(itemFactory.getBaseItem(wand)).thenReturn(Optional.of(wandItem));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a player's own chain fires for that player only")
    void ownChainFiresForThatPlayerOnly() {
        give(alice, chain(InteractionInputs.RIGHT_CLICK, new Record("leap")));

        assertTrue(dispatcher.dispatch(alice, InteractionInputs.RIGHT_CLICK, null, null));
        assertFalse(dispatcher.dispatch(bob, InteractionInputs.RIGHT_CLICK, null, null));

        assertEquals(List.of("leap"), ran);
    }

    @Test
    @DisplayName("the held item's chain wins a click both bind, and the player's chain gets it when the item doesn't")
    void itemChainGoesFirst() {
        wandChain.addRoot(node(InteractionInputs.RIGHT_CLICK, new Record("item ability")));
        give(alice, chain(InteractionInputs.RIGHT_CLICK, new Record("skill")),
                chain(InteractionInputs.LEFT_CLICK, new Record("other skill")));

        dispatcher.dispatch(alice, InteractionInputs.RIGHT_CLICK, wand, null);
        dispatcher.dispatch(alice, InteractionInputs.LEFT_CLICK, wand, null);

        assertEquals(List.of("item ability", "other skill"), ran);
    }

    @Test
    @DisplayName("an item ability works unchanged when no player chain binds its input")
    void itemAbilitiesUnchanged() {
        wandChain.addRoot(node(InteractionInputs.RIGHT_CLICK, new Record("item ability")));
        give(alice, chain(InteractionInputs.DAMAGE_DEALT, new Record("passive")));

        assertTrue(dispatcher.dispatch(alice, InteractionInputs.RIGHT_CLICK, wand, null));
        assertTrue(dispatcher.dispatch(bob, InteractionInputs.RIGHT_CLICK, wand, null));

        assertEquals(List.of("item ability", "item ability"), ran);
    }

    @Test
    @DisplayName("a channel keeps running through repeated clicks, and keeps them even from an item that binds them")
    void channelSurvivesRepeatedInputs() {
        final Channel channel = new Channel();
        final InteractionChainNode node = node(InteractionInputs.RIGHT_CLICK, channel);
        final InteractionChain skillChain = new InteractionChain();
        skillChain.addRoot(node);
        give(alice, skillChain);
        wandChain.addRoot(node(InteractionInputs.RIGHT_CLICK, new Record("item ability")));
        wandChain.addRoot(node(InteractionInputs.LEFT_CLICK, new Record("item swing")));

        assertTrue(dispatcher.dispatch(alice, InteractionInputs.RIGHT_CLICK, null, null));
        for (int i = 0; i < 3; i++) {
            assertTrue(dispatcher.dispatch(alice, InteractionInputs.RIGHT_CLICK, null, null), "the click is taken");
        }
        assertTrue(dispatcher.dispatch(alice, InteractionInputs.RIGHT_CLICK, wand, null), "the channel keeps it");
        assertTrue(dispatcher.dispatch(alice, InteractionInputs.LEFT_CLICK, wand, null));

        assertEquals(1, channel.runs, "the channel was started once and never restarted");
        assertTrue(tracker.isRunning(new ActiveInteractionKey(alice.getUniqueId(), node)));
        assertEquals(List.of("item swing"), ran, "an input the channel doesn't bind still reaches the item");
    }

    @Test
    @DisplayName("passives fire whatever is held, alongside the item's own")
    void passivesFireWhateverIsHeld() {
        wandChain.addRoot(node(InteractionInputs.DAMAGE_DEALT, new Record("item passive")));
        give(alice, chain(InteractionInputs.DAMAGE_DEALT, new Record("armour passive A")),
                chain(InteractionInputs.DAMAGE_DEALT, new Record("armour passive B")));

        dispatcher.dispatch(alice, InteractionInputs.DAMAGE_DEALT, null, null);
        dispatcher.dispatch(alice, InteractionInputs.DAMAGE_DEALT, new ItemStack(Material.STICK), null);
        dispatcher.dispatch(alice, InteractionInputs.DAMAGE_DEALT, wand, null);

        assertEquals(List.of("armour passive A", "armour passive B", "armour passive A", "armour passive B",
                "item passive", "armour passive A", "armour passive B"), ran);
    }

    @Test
    @DisplayName("a tick only reaches chains that bind it")
    void tickOnlyReachesBoundChains() {
        give(alice, chain(InteractionInputs.TICK, new Record("aura")),
                chain(InteractionInputs.RIGHT_CLICK, new Record("skill")));

        assertTrue(dispatcher.dispatch(alice, InteractionInputs.TICK, wand, null));
        assertFalse(dispatcher.dispatch(bob, InteractionInputs.TICK, wand, null));

        assertEquals(List.of("aura"), ran);
    }

    @Test
    @DisplayName("a tick no chain binds never resolves the held item")
    void unboundTickNeverResolvesTheItem() {
        wandChain.addRoot(node(InteractionInputs.RIGHT_CLICK, new Record("item ability")));
        give(alice, chain(InteractionInputs.RIGHT_CLICK, new Record("skill")));

        assertFalse(dispatcher.dispatch(alice, InteractionInputs.TICK, wand, null));
        assertFalse(dispatcher.dispatch(alice, InteractionInputs.TICK, new ItemStack(Material.STICK), null));
        assertFalse(dispatcher.dispatch(bob, InteractionInputs.TICK, null, null));

        verify(itemFactory, never()).fromItemStack(any());
        assertEquals(List.of(), ran);
    }

    @Test
    @DisplayName("a tick the held item's chain binds still runs it, with the item resolved")
    void boundItemTickRuns() {
        wandChain.addRoot(node(InteractionInputs.TICK, new Record("item tick")));

        assertTrue(dispatcher.dispatch(alice, InteractionInputs.TICK, wand, null));
        assertTrue(dispatcher.dispatch(bob, InteractionInputs.TICK, wand, null));

        assertEquals(List.of("item tick", "item tick"), ran);
        verify(itemFactory, times(2)).fromItemStack(wand);
    }

    @Test
    @DisplayName("a cached chain is the same instance until its signature changes")
    void cachedChainIsStable() {
        final ActorChainCache<String> cache = new ActorChainCache<>(tracker);
        final UUID id = alice.getUniqueId();

        final InteractionChain first = cache.get(id, "sword", "leap", () -> chain(InteractionInputs.RIGHT_CLICK,
                new Record("leap"))).orElseThrow();
        final InteractionChain again = cache.get(id, "sword", "leap", () -> {
            throw new AssertionError("rebuilt with the same signature");
        }).orElseThrow();
        final InteractionChain other = cache.get(bob.getUniqueId(), "sword", "leap", () -> chain(
                InteractionInputs.RIGHT_CLICK, new Record("leap"))).orElseThrow();
        final InteractionChain swapped = cache.get(id, "sword", "recoil", () -> chain(InteractionInputs.RIGHT_CLICK,
                new Record("recoil"))).orElseThrow();

        assertSame(first, again);
        assertNotSame(first, other, "each player has their own chain");
        assertNotSame(first, swapped);
        assertTrue(cache.get(id, "axe", null, () -> {
            throw new AssertionError("an empty slot builds nothing");
        }).isEmpty());
    }

    @Test
    @DisplayName("swapping a node mid-channel cancels the channel and clears the old chain's state")
    void swapCleansUpRunningState() {
        final ActorChainCache<String> cache = new ActorChainCache<>(tracker);
        final UUID id = alice.getUniqueId();
        final Channel channel = new Channel();
        final InteractionChainNode channelNode = node(InteractionInputs.RIGHT_CLICK, channel);
        final InteractionChain base = cache.get(id, "sword", "lazer", () -> {
            final InteractionChain chain = new InteractionChain();
            chain.addRoot(channelNode);
            return chain;
        }).orElseThrow();
        give(alice, base);
        dispatcher.dispatch(alice, InteractionInputs.RIGHT_CLICK, null, null);
        assertTrue(tracker.isRunning(new ActiveInteractionKey(id, channelNode)));
        assertTrue(tracker.isRunning(id, base));

        final InteractionChain overridden = cache.get(id, "sword", "override", () -> chain(
                InteractionInputs.RIGHT_CLICK, new Record("override"))).orElseThrow();
        give(alice, overridden);

        assertFalse(tracker.isRunning(new ActiveInteractionKey(id, channelNode)), "the channel was cancelled");
        assertEquals(List.of(new InteractionResult.Fail(InteractionResult.FailReason.CANCELLED, "Chain replaced")),
                channel.finished, "the channel was told it stopped");
        assertFalse(tracker.isRunning(id, base));
        assertTrue(states.findActiveChain(id, base).isEmpty(), "the old chain's state is gone");

        assertTrue(dispatcher.dispatch(alice, InteractionInputs.RIGHT_CLICK, null, null));
        assertEquals(List.of("override"), ran, "the next click reaches the new node at once");
    }

    @Test
    @DisplayName("clearing a player's chains cancels whatever they had running")
    void removeAllCancels() {
        final ActorChainCache<String> cache = new ActorChainCache<>(tracker);
        final UUID id = alice.getUniqueId();
        final Channel channel = new Channel();
        final InteractionChainNode channelNode = node(InteractionInputs.RIGHT_CLICK, channel);
        give(alice, cache.get(id, "sword", "lazer", () -> {
            final InteractionChain chain = new InteractionChain();
            chain.addRoot(channelNode);
            return chain;
        }).orElseThrow());
        dispatcher.dispatch(alice, InteractionInputs.RIGHT_CLICK, null, null);

        cache.removeAll(id);

        assertFalse(tracker.isRunning(new ActiveInteractionKey(id, channelNode)));
        assertTrue(cache.peek(id, "sword").isEmpty());
    }

    private void give(LivingEntity player, InteractionChain... chains) {
        playerChains.put(player.getUniqueId(), List.of(chains));
    }

    private static InteractionChain chain(InteractionInput input, AbstractInteraction interaction) {
        final InteractionChain chain = new InteractionChain();
        chain.addRoot(node(input, interaction));
        return chain;
    }

    private static InteractionChainNode node(InteractionInput input, AbstractInteraction interaction) {
        return new InteractionChainNode(input, interaction, Timing.ZERO, Timing.ZERO, InputCount.ONE);
    }

    private static <T> T build(Class<T> type, Class<?>[] parameters, Object... arguments)
            throws ReflectiveOperationException {
        final Constructor<T> constructor = type.getDeclaredConstructor(parameters);
        constructor.setAccessible(true);
        return constructor.newInstance(arguments);
    }

    /** Notes its name each time it runs. */
    private final class Record extends AbstractInteraction {

        private Record(String name) {
            super(name);
        }

        @Override
        protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                        @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            ran.add(getName());
            return InteractionResult.Success.ADVANCE;
        }
    }

    /** Keeps running until it is stopped, and notes how it finished. */
    private static final class Channel extends AbstractInteraction {

        private final List<InteractionResult> finished = new ArrayList<>();
        private int runs;

        private Channel() {
            super("channel");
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
