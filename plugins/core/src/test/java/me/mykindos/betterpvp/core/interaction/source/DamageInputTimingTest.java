package me.mykindos.betterpvp.core.interaction.source;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.executor.ExecutionPipeline;
import me.mykindos.betterpvp.core.interaction.executor.InputRouter;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.executor.ResultHandler;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginManagerMock;
import org.bukkit.event.Event;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Timings the ADR asked CLANS-227 to capture: what one damage event costs when skills listen for it, against when it
 * reaches skills through the damager's and damagee's own chains. Opt-in, as timings don't belong in CI:
 * {@code BPVP_TIMINGS=1 ./gradlew :core:test --tests '*DamageInputTimingTest'}.
 * <p>
 * The listener side is modelled as direct calls (a lower bound: Paper's generated executors add a little per
 * handler), each returning early unless the damager has the skill, as almost all do. The interaction side runs the
 * real dispatcher, executor and tracker, with the chains a pilot Assassin has: two passives and a weapon skill's
 * background chain, offered at all four early priorities.
 */
@EnabledIfEnvironmentVariable(named = "BPVP_TIMINGS", matches = "1")
class DamageInputTimingTest {

    /** Damage handlers across the skills before the pilot: 74 left after it, plus the 6 it moved. */
    private static final int LISTENER_HANDLERS = 80;
    private static final int WARMUP = 20_000;
    private static final int EVENTS = 100_000;

    private final ActorChainRegistry registry = new ActorChainRegistry();
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private PlayerMock attacker;
    private PlayerMock victim;
    private InteractionDispatcher dispatcher;
    private InteractionStateManager states;
    private long events;
    private long hits;
    private long sink;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        // MockBukkit records every event it fires, which would swamp the timing. With no listeners registered,
        // Paper's callEvent costs next to nothing, so the events go nowhere here.
        server = MockBukkit.mock(new QuietServer());
        attacker = server.addPlayer();
        victim = server.addPlayer();
        states = build(InteractionStateManager.class,
                new Class<?>[]{ClientManager.class, EnergyService.class, EffectManager.class},
                clients, mock(EnergyService.class), mock(EffectManager.class));
        // A real search over a stored client, as ClientManager does for an online player
        final Client client = mock(Client.class);
        when(clients.search()).thenAnswer(call -> new SearchEngineBase<Client>(id -> Optional.of(client), id -> Optional.empty(), name -> Optional.empty()));
        final InteractionExecutor executor = build(InteractionExecutor.class,
                new Class<?>[]{ClientManager.class, EnergyService.class, EffectManager.class, InputRouter.class,
                        ExecutionPipeline.class, ResultHandler.class},
                clients, mock(EnergyService.class), mock(EffectManager.class),
                build(InputRouter.class, new Class<?>[]{InteractionStateManager.class}, states),
                build(ExecutionPipeline.class, new Class<?>[0]),
                build(ResultHandler.class, new Class<?>[]{InteractionStateManager.class}, states));
        final ActiveInteractionTracker tracker = build(ActiveInteractionTracker.class,
                new Class<?>[]{InteractionExecutor.class, InteractionStateManager.class}, executor, states);
        final ItemFactory items = mock(ItemFactory.class);
        when(items.fromItemStack(any())).thenReturn(Optional.empty());
        dispatcher = new InteractionDispatcher(items, executor, tracker, registry);

        // Backstab and Viper Strikes on hits dealt, Blink's suffocation check on hits taken
        final List<InteractionChain> assassin = List.of(
                chain(EarlyDamageInputs.DAMAGE_DEALT_NORMAL, new Hit()),
                chain(EarlyDamageInputs.DAMAGE_DEALT_NORMAL, new Hit()),
                chain(EarlyDamageInputs.DAMAGE_TAKEN_NORMAL, new Hit()));
        registry.register((actor, item) -> assassin);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
        System.out.println("(sink " + sink + ")");
    }

    @Test
    void timeOneDamageEvent() {
        final List<Consumer<Player>> handlers = listenerHandlers();
        final Map<String, Long> results = new HashMap<>();
        for (int round = 0; round < 3; round++) {
            results.put("listeners", time(WARMUP, EVENTS, () -> listeners(handlers)));
            results.put("interactions", time(WARMUP, EVENTS, this::interactions));
            results.put("client lookup (test mock)", time(WARMUP, EVENTS, () -> {
                sink += clients.search().online(attacker).hashCode();
                sink += clients.search().online(victim).hashCode();
            }));
            System.out.println("round " + round + ": " + results);
        }
        // Each event should run both passives on the hit dealt and the background root on the hit taken
        assertEquals(3.0, (double) hits / events, 0.001, "interactions that ran per damage event");
    }

    private void listeners(List<Consumer<Player>> handlers) {
        for (Consumer<Player> handler : handlers) {
            handler.accept(attacker);
        }
    }

    /**
     * The server clears finished execution states on its 50 ms tick. Without that they pile up and every lookup scans
     * them all, so tick as a busy fight would: about 10 damage events per tick.
     */
    private void interactions() {
        if (++events % 10 == 0) {
            states.tick();
        }
        for (EventPriority priority : new EventPriority[]{EventPriority.LOW, EventPriority.NORMAL, EventPriority.HIGH,
                EventPriority.HIGHEST}) {
            dispatcher.dispatchToActorChains(attacker, EarlyDamageInputs.of(true, priority), null, context -> {
                context.set(InputMeta.DAMAGE_AMOUNT, 4.0);
                context.set(InputMeta.DAMAGER, attacker);
                context.set(InputMeta.TARGET, victim);
            });
            dispatcher.dispatchToActorChains(victim, EarlyDamageInputs.of(false, priority), null, context -> {
                context.set(InputMeta.DAMAGE_AMOUNT, 4.0);
                context.set(InputMeta.DAMAGER, attacker);
                context.set(InputMeta.TARGET, victim);
            });
        }
    }

    /** Each handler looks the damager's skill level up and returns, as a skill handler does for a player without it. */
    private List<Consumer<Player>> listenerHandlers() {
        final Map<UUID, Map<String, Integer>> builds = new HashMap<>();
        builds.put(attacker.getUniqueId(), Map.of("Backstab", 3, "Viper Strikes", 2));
        final List<Consumer<Player>> handlers = new ArrayList<>(LISTENER_HANDLERS);
        for (int i = 0; i < LISTENER_HANDLERS; i++) {
            final String skill = i == 0 ? "Backstab" : i == 1 ? "Viper Strikes" : "Skill " + i;
            handlers.add(player -> {
                final Map<String, Integer> build = builds.get(player.getUniqueId());
                final int level = build == null ? 0 : build.getOrDefault(skill, 0);
                if (level > 0) {
                    sink += level;
                }
            });
        }
        return handlers;
    }

    /** @return nanoseconds per call, after warming up */
    private static long time(int warmup, int calls, Runnable call) {
        for (int i = 0; i < warmup; i++) {
            call.run();
        }
        final long start = System.nanoTime();
        for (int i = 0; i < calls; i++) {
            call.run();
        }
        return (System.nanoTime() - start) / calls;
    }

    private static InteractionChain chain(EarlyDamageInputs input, AbstractInteraction interaction) {
        final InteractionChain chain = new InteractionChain();
        chain.addRoot(new InteractionChainNode(input, interaction, Timing.ZERO, Timing.ZERO, InputCount.ONE));
        return chain;
    }

    private static <T> T build(Class<T> type, Class<?>[] parameters, Object... arguments)
            throws ReflectiveOperationException {
        final Constructor<T> constructor = type.getDeclaredConstructor(parameters);
        constructor.setAccessible(true);
        return constructor.newInstance(arguments);
    }

    /** A server whose events go to no listener. */
    private static final class QuietServer extends ServerMock {

        private PluginManagerMock quiet;

        @Override
        public @NotNull PluginManagerMock getPluginManager() {
            // Made on first use: ServerMock's constructor may already ask for it
            if (quiet == null) {
                quiet = new PluginManagerMock(this) {
                    @Override
                    public void callEvent(@NotNull Event event) {
                        // no listeners
                    }
                };
            }
            return quiet;
        }
    }

    /** A passive's hit: reads the damage and finishes. */
    private final class Hit extends AbstractInteraction {

        private Hit() {
            super("hit");
        }

        @Override
        protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                        @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            hits++;
            sink += context.getOrDefault(InputMeta.DAMAGE_AMOUNT, 0.0).longValue();
            return InteractionResult.Success.ADVANCE;
        }
    }
}
