package me.mykindos.betterpvp.core.interaction.tracker;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.click.events.RightClickEndEvent;
import me.mykindos.betterpvp.core.combat.click.events.RightClickEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.executor.ExecutionPipeline;
import me.mykindos.betterpvp.core.interaction.executor.InputRouter;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.executor.ResultHandler;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Holding right click: the first tick is marked first, later ticks continue the same hold, letting go runs a last
 * tick, and switching items or failing ends the hold early.
 */
class HoldTrackerTest {

    private final List<String> ran = new ArrayList<>();
    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final ItemInstance item = mock(ItemInstance.class);
    private ItemStack stack;
    private final InteractionChain chain = new InteractionChain();
    private ServerMock server;
    private PlayerMock player;
    private InteractionExecutor executor;
    private ActiveInteractionTracker active;
    private HoldTracker holds;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        stack = new ItemStack(Material.BOW);
        player.getInventory().setItemInMainHand(stack);
        // The engine's parts are built by Dagger through package-private constructors
        final InteractionStateManager states = make(InteractionStateManager.class, mock(ClientManager.class),
                mock(EnergyService.class), mock(EffectManager.class));
        executor = make(InteractionExecutor.class, mock(ClientManager.class, RETURNS_DEEP_STUBS),
                mock(EnergyService.class), mock(EffectManager.class), make(InputRouter.class, states),
                make(ExecutionPipeline.class), make(ResultHandler.class, states));
        active = new ActiveInteractionTracker(executor, states);
        holds = new HoldTracker(itemFactory, executor, active);
        final InteractionContainerComponent container = mock(InteractionContainerComponent.class);
        when(container.getChain()).thenReturn(chain);
        when(container.findRoot(any())).thenAnswer(call -> chain.findRoot(call.getArgument(0)));
        when(item.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.of(container));
        when(item.getItemStack()).thenReturn(stack);
        when(itemFactory.fromItemStack(stack)).thenReturn(Optional.of(item));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aHoldRunsAFirstTickThenContinuesUntilLetGo() {
        chain.addRoot(node(InteractionInputs.HOLD_RIGHT_CLICK, "draw", InteractionResult.Success.ADVANCE));
        holds.updateHeldItem(player, stack);

        rightClick(false);
        rightClick(true);
        rightClick(true);
        holds.onRightClickEnd(new RightClickEndEvent(player));
        holds.onRightClickEnd(new RightClickEndEvent(player));

        assertEquals(List.of("draw first", "draw", "draw", "draw last"), ran);
    }

    @Test
    void aHoldThatFailsEndsThereAndLettingGoRunsNothingMore() {
        chain.addRoot(node(InteractionInputs.HOLD_RIGHT_CLICK, "draw",
                new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS, null)));
        holds.updateHeldItem(player, stack);

        rightClick(false);
        holds.onRightClickEnd(new RightClickEndEvent(player));

        assertEquals(List.of("draw first"), ran);
    }

    @Test
    void switchingAwayMidHoldEndsTheHoldAndDropsTheItem() {
        chain.addRoot(node(InteractionInputs.HOLD_RIGHT_CLICK, "draw", InteractionResult.Success.ADVANCE));
        holds.updateHeldItem(player, stack);
        rightClick(false);

        holds.updateHeldItem(player, null);
        rightClick(true);

        assertEquals(List.of("draw first", "draw last"), ran);
        assertTrue(holds.getHoldData(player.getUniqueId()).isEmpty());
    }

    @Test
    void onlyItemsWithInteractionsAreHeldAndTheOffHandIsIgnored() {
        chain.addRoot(node(InteractionInputs.HOLD_RIGHT_CLICK, "draw", InteractionResult.Success.ADVANCE));
        final ItemStack plain = new ItemStack(Material.STONE);
        when(itemFactory.fromItemStack(plain)).thenReturn(Optional.empty());

        holds.updateHeldItem(player, plain);
        assertTrue(holds.getHoldData(player.getUniqueId()).isEmpty());
        holds.updateHeldItem(player, new ItemStack(Material.AIR));
        assertTrue(holds.getHoldData(player.getUniqueId()).isEmpty());

        holds.updateHeldItem(player, stack);
        holds.onRightClick(new RightClickEvent(player, null, false, EquipmentSlot.OFF_HAND));
        assertEquals(List.of(), ran);

        holds.removeActor(player.getUniqueId());
        rightClick(false);
        assertEquals(List.of(), ran);
    }

    @Test
    void aPassiveHoldInteractionRunsEveryTickWhileHeldAndStopsOnceTheHolderIsGone() {
        chain.addRoot(node(InteractionInputs.HOLD, "aura", InteractionResult.Success.ADVANCE));
        holds.updateHeldItem(player, stack);

        holds.onHold();
        holds.onHold();
        assertEquals(2, ran.size());

        player.setHealth(0);
        holds.onHold();
        holds.onHold();

        assertEquals(2, ran.size());
        assertTrue(holds.getHoldData(player.getUniqueId()).isEmpty());
    }

    @SuppressWarnings("unchecked")
    private static <T> T make(Class<T> type, Object... arguments) {
        try {
            for (Constructor<?> constructor : type.getDeclaredConstructors()) {
                if (constructor.getParameterCount() == arguments.length) {
                    constructor.setAccessible(true);
                    return (T) constructor.newInstance(arguments);
                }
            }
            throw new IllegalStateException(type + " has no constructor taking " + arguments.length);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private void rightClick(boolean continuing) {
        holds.onRightClick(new RightClickEvent(player, null, continuing, EquipmentSlot.HAND));
    }

    private InteractionChainNode node(InteractionInputs input, String name, InteractionResult result) {
        return new InteractionChainNode(input, new Recorded(name, result), Timing.ZERO, Timing.ZERO, InputCount.ONE);
    }

    /** Notes each tick it runs, marked first or last when the hold says so. */
    private final class Recorded extends AbstractInteraction {

        private final InteractionResult result;

        private Recorded(String name, InteractionResult result) {
            super(name);
            this.result = result;
        }

        @Override
        protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                        @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            final String mark = context.has(InputMeta.FIRST_RUN) ? " first" : context.has(InputMeta.LAST_RUN) ? " last" : "";
            ran.add(getName() + mark);
            return result;
        }
    }
}
