package me.mykindos.betterpvp.core.interaction.listener;

import com.destroystokyo.paper.event.player.PlayerReadyArrowEvent;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.context.ExecutionKey;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.executor.ExecutionPipeline;
import me.mykindos.betterpvp.core.interaction.executor.InputRouter;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.executor.ResultHandler;
import me.mykindos.betterpvp.core.interaction.source.ActorChainRegistry;
import me.mykindos.betterpvp.core.interaction.source.InteractionDispatcher;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteraction;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionKey;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Item;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryView;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Projectile, bow, drop, sprint and tick events reach the chain node bound to their input, through the real executor,
 * with what they are about in the context.
 */
class ActionInputListenerTest {

    /** Every input the listener can send, each bound to its own node on the wand. */
    private static final List<InteractionInputs> NEW_INPUTS = List.of(InteractionInputs.PROJECTILE_LAUNCH,
            InteractionInputs.PROJECTILE_HIT, InteractionInputs.BOW_DRAW, InteractionInputs.BOW_SHOOT,
            InteractionInputs.DROP_ITEM, InteractionInputs.SPRINT_START, InteractionInputs.TICK);

    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final ActiveInteractionTracker active = mock(ActiveInteractionTracker.class);
    private final Map<ActiveInteractionKey, ActiveInteraction> running = new HashMap<>();
    private final List<Run> runs = new ArrayList<>();
    private ServerMock server;
    private PlayerMock player;
    private ItemStack wand;
    private ActionInputListener listener;

    /** What one node saw when it ran. */
    private record Run(InteractionInput input, InteractionContext context, Map<ExecutionKey<?>, Object> meta) {

        Object get(ExecutionKey<?> key) {
            return meta.get(key);
        }
    }

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        server = MockBukkit.mock();
        player = server.addPlayer();

        // The executor's parts have package-private constructors, as Dagger builds them
        final InteractionStateManager states = build(InteractionStateManager.class,
                new Class<?>[]{ClientManager.class, EnergyService.class, EffectManager.class},
                mock(ClientManager.class), mock(EnergyService.class), mock(EffectManager.class));
        final InteractionExecutor executor = build(InteractionExecutor.class,
                new Class<?>[]{ClientManager.class, EnergyService.class, EffectManager.class, InputRouter.class,
                        ExecutionPipeline.class, ResultHandler.class},
                mock(ClientManager.class, RETURNS_DEEP_STUBS), mock(EnergyService.class), mock(EffectManager.class),
                build(InputRouter.class, new Class<?>[]{InteractionStateManager.class}, states),
                build(ExecutionPipeline.class, new Class<?>[0]),
                build(ResultHandler.class, new Class<?>[]{InteractionStateManager.class}, states));
        when(active.getActiveInteractions()).thenReturn(running);
        listener = new ActionInputListener(new InteractionDispatcher(itemFactory, executor, active, new ActorChainRegistry()));

        final InteractionContainerComponent.Builder builder = InteractionContainerComponent.builder();
        for (InteractionInputs input : NEW_INPUTS) {
            builder.hiddenRoot(input, new Recorder(input));
        }
        wand = new ItemStack(Material.BOW);
        when(itemFactory.fromItemStack(any())).thenAnswer(call -> Optional.empty());
        stub(wand, builder.build());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aLaunchedProjectileReachesTheShootersLaunchNode() {
        hold(wand);
        final Arrow arrow = arrowFrom(player);
        final ProjectileLaunchEvent launch = new ProjectileLaunchEvent(arrow);

        listener.onProjectileLaunch(launch);

        final Run run = only(InteractionInputs.PROJECTILE_LAUNCH);
        assertEquals(arrow, run.get(InputMeta.PROJECTILE));
        assertEquals(player, run.get(InputMeta.SHOOTER));
        assertEquals(launch, run.get(InputMeta.PROJECTILE_LAUNCH_EVENT));
    }

    @Test
    void aProjectileHittingAnEntityHandsOverWhatItHit() {
        hold(wand);
        final Arrow arrow = arrowFrom(player);
        final Zombie zombie = server.getWorlds().getFirst().spawn(player.getLocation(), Zombie.class);

        listener.onProjectileHit(new ProjectileHitEvent(arrow, zombie));

        final Run run = only(InteractionInputs.PROJECTILE_HIT);
        assertEquals(arrow, run.get(InputMeta.PROJECTILE));
        assertEquals(player, run.get(InputMeta.SHOOTER));
        assertEquals(zombie, run.get(InputMeta.PROJECTILE_HIT_ENTITY));
        assertEquals(arrow.getLocation(), run.get(InputMeta.PROJECTILE_HIT_LOCATION));
        assertFalse(run.meta().containsKey(InputMeta.PROJECTILE_HIT_BLOCK));
    }

    @Test
    void aProjectileHittingABlockHandsOverTheBlock() {
        hold(wand);
        final Arrow arrow = arrowFrom(player);
        final Block stone = player.getWorld().getBlockAt(0, 10, 0);
        stone.setType(Material.STONE);

        listener.onProjectileHit(new ProjectileHitEvent(arrow, stone));

        final Run run = only(InteractionInputs.PROJECTILE_HIT);
        assertEquals(stone, run.get(InputMeta.PROJECTILE_HIT_BLOCK));
        assertFalse(run.meta().containsKey(InputMeta.PROJECTILE_HIT_ENTITY));
    }

    @Test
    void drawingAndShootingABowReachTheBowsNodes() {
        final ItemStack arrows = new ItemStack(Material.ARROW);
        final Arrow arrow = arrowFrom(player);
        listener.onBowDraw(new PlayerReadyArrowEvent(player, wand, arrows));
        final EntityShootBowEvent shot = new EntityShootBowEvent(player, wand, arrows, arrow,
                EquipmentSlot.HAND, 0.75f, true);
        listener.onBowShoot(shot);

        final Run draw = only(InteractionInputs.BOW_DRAW);
        assertEquals(wand, draw.get(InputMeta.BOW));
        assertEquals(arrows, draw.get(InputMeta.ARROW_ITEM));
        final Run shoot = only(InteractionInputs.BOW_SHOOT);
        assertEquals(wand, shoot.get(InputMeta.BOW));
        assertEquals(0.75, (Double) shoot.get(InputMeta.BOW_FORCE), 1e-6);
        assertEquals(arrow, shoot.get(InputMeta.PROJECTILE));
        assertEquals(shot, shoot.get(InputMeta.BOW_SHOOT_EVENT));
        assertEquals(player, shoot.get(InputMeta.SHOOTER));
    }

    @Test
    void droppingTheItemRunsItsDropNodeAndKeepsItInHand() {
        final Item dropped = droppedItem(wand);
        final PlayerDropItemEvent drop = new PlayerDropItemEvent(player, dropped);

        listener.onDrop(drop);

        assertEquals(dropped, only(InteractionInputs.DROP_ITEM).get(InputMeta.DROPPED_ITEM));
        assertTrue(drop.isCancelled());
    }

    @Test
    void aDropFromAnInventoryScreenIsNotTheDropKey() {
        listener.onInventoryDrop(inventoryClick(InventoryAction.DROP_ONE_SLOT));
        final PlayerDropItemEvent fromScreen = new PlayerDropItemEvent(player, droppedItem(wand));
        listener.onDrop(fromScreen);
        final PlayerDropItemEvent fromKey = new PlayerDropItemEvent(player, droppedItem(wand));
        listener.onDrop(fromKey);

        assertFalse(fromScreen.isCancelled());
        assertTrue(fromKey.isCancelled(), "only the one drop after the screen is skipped");
        assertEquals(1, runsOf(InteractionInputs.DROP_ITEM).size());
    }

    @Test
    void droppingAnItemWithoutInteractionsLeavesTheDropAlone() {
        final PlayerDropItemEvent drop = new PlayerDropItemEvent(player, droppedItem(new ItemStack(Material.STICK)));

        listener.onDrop(drop);

        assertFalse(drop.isCancelled());
        assertEquals(List.of(), runs);
    }

    @Test
    void onlyStartingToSprintIsAnInput() {
        hold(wand);
        listener.onSprintStart(new PlayerToggleSprintEvent(player, true));
        listener.onSprintStart(new PlayerToggleSprintEvent(player, false));

        assertEquals(1, runsOf(InteractionInputs.SPRINT_START).size());
        assertEquals(1, runs.size());
    }

    @Test
    void theTickInputFiresEveryTickForAPlayerWithANodeBoundToIt() {
        hold(wand);

        listener.onTick();
        listener.onTick();

        assertEquals(2, runsOf(InteractionInputs.TICK).size());
    }

    @Test
    void theTickInputDoesNotFireForPlayersWithNoNodeBoundToIt() {
        final InteractionContainerComponent clickOnly = InteractionContainerComponent.builder()
                .hiddenRoot(InteractionInputs.RIGHT_CLICK, new Recorder(InteractionInputs.RIGHT_CLICK)).build();
        final ItemStack sword = new ItemStack(Material.IRON_SWORD);
        stub(sword, clickOnly);
        hold(sword);
        final PlayerMock emptyHanded = server.addPlayer();
        emptyHanded.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        final PlayerMock withStick = server.addPlayer();
        withStick.getInventory().setItemInMainHand(new ItemStack(Material.STICK));
        final PlayerMock withWand = server.addPlayer();
        withWand.getInventory().setItemInMainHand(wand);

        listener.onTick();

        assertEquals(1, runsOf(InteractionInputs.TICK).size(), "only the player holding the wand");
    }

    @Test
    void theNewInputsNeedAnItemWithInteractions() {
        hold(new ItemStack(Material.STICK));
        final Arrow arrow = arrowFrom(player);
        listener.onProjectileLaunch(new ProjectileLaunchEvent(arrow));
        listener.onProjectileHit(new ProjectileHitEvent(arrow));
        listener.onSprintStart(new PlayerToggleSprintEvent(player, true));
        listener.onBowDraw(new PlayerReadyArrowEvent(player, new ItemStack(Material.CROSSBOW), new ItemStack(Material.ARROW)));
        listener.onTick();
        final Arrow unowned = mock(Arrow.class);
        listener.onProjectileLaunch(new ProjectileLaunchEvent(unowned));

        assertEquals(List.of(), runs);
    }

    @Test
    void leavingForgetsAPendingInventoryDrop() {
        listener.onInventoryDrop(inventoryClick(InventoryAction.DROP_ALL_SLOT));
        listener.onQuit(new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
        final PlayerDropItemEvent drop = new PlayerDropItemEvent(player, droppedItem(wand));

        listener.onDrop(drop);

        assertTrue(drop.isCancelled());
    }

    private static <T> T build(Class<T> type, Class<?>[] parameters, Object... arguments)
            throws ReflectiveOperationException {
        final Constructor<T> constructor = type.getDeclaredConstructor(parameters);
        constructor.setAccessible(true);
        return constructor.newInstance(arguments);
    }

    private void stub(ItemStack stack, InteractionContainerComponent container) {
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.of(container));
        when(instance.getItemStack()).thenReturn(stack);
        when(itemFactory.fromItemStack(stack)).thenReturn(Optional.of(instance));
        final BaseItem baseItem = mock(BaseItem.class);
        when(baseItem.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.of(container));
        when(itemFactory.getBaseItem(stack)).thenReturn(Optional.of(baseItem));
    }

    private void hold(ItemStack stack) {
        player.getInventory().setItemInMainHand(stack);
    }

    private Arrow arrowFrom(PlayerMock shooter) {
        final Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(shooter);
        when(arrow.getLocation()).thenReturn(new Location(shooter.getWorld(), 1, 2, 3));
        return arrow;
    }

    private Item droppedItem(ItemStack stack) {
        final Item item = mock(Item.class);
        when(item.getItemStack()).thenReturn(stack);
        return item;
    }

    private InventoryClickEvent inventoryClick(InventoryAction action) {
        final InventoryView view = mock(InventoryView.class);
        when(view.getPlayer()).thenReturn(player);
        when(view.getBottomInventory()).thenReturn(player.getInventory());
        when(view.getTopInventory()).thenReturn(player.getInventory());
        when(view.convertSlot(0)).thenReturn(0);
        return new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, 0, ClickType.DROP, action);
    }

    private List<Run> runsOf(InteractionInput input) {
        return runs.stream().filter(run -> run.input() == input).toList();
    }

    private Run only(InteractionInput input) {
        final List<Run> matching = runsOf(input);
        assertEquals(1, matching.size(), "one run of " + input.getName() + " in " + runs);
        return matching.getFirst();
    }

    /** A node that notes which input ran it and every input meta value it could see. */
    private final class Recorder extends AbstractInteraction {

        private static final List<ExecutionKey<?>> KEYS = List.of(InputMeta.PROJECTILE, InputMeta.SHOOTER,
                InputMeta.PROJECTILE_LAUNCH_EVENT, InputMeta.PROJECTILE_HIT_EVENT, InputMeta.PROJECTILE_HIT_ENTITY,
                InputMeta.PROJECTILE_HIT_BLOCK, InputMeta.PROJECTILE_HIT_LOCATION, InputMeta.BOW, InputMeta.ARROW_ITEM,
                InputMeta.BOW_FORCE, InputMeta.BOW_SHOOT_EVENT, InputMeta.DROPPED_ITEM);

        private final InteractionInput input;

        private Recorder(InteractionInput input) {
            super("recorder-" + input.getName());
            this.input = input;
        }

        @Override
        protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                        @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            final Map<ExecutionKey<?>, Object> meta = new HashMap<>();
            for (ExecutionKey<?> key : KEYS) {
                context.get(key).ifPresent(value -> meta.put(key, value));
            }
            runs.add(new Run(input, context, meta));
            return InteractionResult.Success.ADVANCE;
        }
    }
}
