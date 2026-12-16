package me.mykindos.betterpvp.core.interaction.listener;

import com.destroystokyo.paper.event.entity.EntityJumpEvent;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.source.ActorChainRegistry;
import me.mykindos.betterpvp.core.interaction.source.InteractionDispatcher;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.interaction.tracker.HoldTracker;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.util.TriState;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Trident;
import org.bukkit.entity.Zombie;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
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
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Which input each Bukkit event becomes for an item with interactions, and what it hands the interaction. */
class InteractionListenerTest {

    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final SmartBlockFactory smartBlocks = mock(SmartBlockFactory.class);
    private final InteractionStateManager states = mock(InteractionStateManager.class);
    private final InteractionExecutor executor = mock(InteractionExecutor.class);
    private final ActiveInteractionTracker active = mock(ActiveInteractionTracker.class);
    private final HoldTracker holds = mock(HoldTracker.class);
    private final ItemInstance item = mock(ItemInstance.class);
    private PacketEventsAPI<?> previousPackets;
    private ServerMock server;
    private PlayerMock player;
    private ItemStack wand;
    private InteractionListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        previousPackets = PacketEvents.getAPI();
        // The listener also watches attack packets, so it signs up with PacketEvents when built
        PacketEvents.setAPI(mock(PacketEventsAPI.class, RETURNS_DEEP_STUBS));
        final ActorChainRegistry actorChains = new ActorChainRegistry();
        listener = new InteractionListener(mock(Core.class), itemFactory, smartBlocks, states,
                new InteractionDispatcher(itemFactory, executor, active, actorChains), actorChains, active, holds);

        wand = new ItemStack(Material.BLAZE_ROD);
        when(itemFactory.fromItemStack(any())).thenReturn(Optional.empty());
        when(itemFactory.fromItemStack(wand)).thenReturn(Optional.of(item));
        when(item.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.of(
                InteractionContainerComponent.builder().hiddenRoot(InteractionInputs.RIGHT_CLICK, new Noop()).build()));
        when(executor.processInput(any(), any(), any(InteractionChain.class), any(), any(), any(), any())).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        PacketEvents.setAPI(previousPackets);
        MockBukkit.unmock();
    }

    @Test
    void clicksBecomeClickInputsAndAreCancelledWhenSomethingRan() {
        hold(wand);
        final PlayerInteractEvent right = interact(Action.RIGHT_CLICK_AIR, null, EquipmentSlot.HAND);
        listener.onInteract(right);
        player.setSneaking(true);
        listener.onInteract(interact(Action.LEFT_CLICK_BLOCK, block(Material.STONE), EquipmentSlot.HAND));
        listener.onInteract(interact(Action.RIGHT_CLICK_BLOCK, block(Material.STONE), EquipmentSlot.HAND));
        player.setSneaking(false);
        listener.onInteract(interact(Action.LEFT_CLICK_AIR, null, EquipmentSlot.HAND));

        assertEquals(List.of(InteractionInputs.RIGHT_CLICK, InteractionInputs.SHIFT_LEFT_CLICK,
                InteractionInputs.SHIFT_RIGHT_CLICK, InteractionInputs.LEFT_CLICK), inputs());
        assertTrue(right.isCancelled());
    }

    @Test
    void aTakenRightClickLeavesASwordsBlockPoseUp() {
        // A weapon sword's use is a block pose that never eats it. Denying that use on every click a channel keeps
        // made the sword drop and rise again with each repeated click.
        final ItemStack sword = new ItemStack(Material.IRON_SWORD);
        sword.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                .consumeSeconds(Float.MAX_VALUE)
                .animation(ItemUseAnimation.BLOCK)
                .build());
        when(itemFactory.fromItemStack(argThat(stack -> stack != null && stack.getType() == Material.IRON_SWORD)))
                .thenReturn(Optional.of(item));
        hold(sword);
        // An item whose use is anything else (eating, drinking, a wand with none) is still stopped
        assertTrue(InteractionListener.keepsBlockPose(Action.RIGHT_CLICK_AIR, sword));
        assertFalse(InteractionListener.keepsBlockPose(Action.LEFT_CLICK_AIR, sword));
        assertFalse(InteractionListener.keepsBlockPose(Action.RIGHT_CLICK_AIR, wand));
        assertFalse(InteractionListener.keepsBlockPose(Action.RIGHT_CLICK_AIR, new ItemStack(Material.BREAD)));

        // Built with the sword itself: MockBukkit's inventory copy drops its data components
        final PlayerInteractEvent air = new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR, sword, null,
                BlockFace.UP, EquipmentSlot.HAND);
        listener.onInteract(air);
        final PlayerInteractEvent onBlock = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, sword,
                block(Material.STONE), BlockFace.UP, EquipmentSlot.HAND);
        listener.onInteract(onBlock);

        assertEquals(List.of(InteractionInputs.RIGHT_CLICK, InteractionInputs.RIGHT_CLICK), inputs());
        assertEquals(Event.Result.DEFAULT, air.useItemInHand(), "the sword stays raised");
        assertEquals(Event.Result.DEFAULT, onBlock.useItemInHand(), "the sword stays raised");
        assertEquals(Event.Result.DENY, onBlock.useInteractedBlock(), "the block still isn't used");

    }

    @Test
    void clicksThatAreNotTheItemsToHandleAreIgnored() {
        hold(wand);
        final PlayerInteractEvent denied = interact(Action.RIGHT_CLICK_AIR, null, EquipmentSlot.HAND);
        denied.setUseItemInHand(Event.Result.DENY);
        listener.onInteract(denied);
        listener.onInteract(interact(Action.RIGHT_CLICK_AIR, null, EquipmentSlot.OFF_HAND));
        listener.onInteract(interact(Action.RIGHT_CLICK_BLOCK, block(Material.LEVER), EquipmentSlot.HAND));
        final Block smart = block(Material.STONE);
        when(smartBlocks.isSmartBlock(smart)).thenReturn(true);
        listener.onInteract(interact(Action.RIGHT_CLICK_BLOCK, smart, EquipmentSlot.HAND));
        listener.onInteract(interact(Action.PHYSICAL, block(Material.STONE), EquipmentSlot.HAND));

        hold(new ItemStack(Material.STICK));
        listener.onInteract(interact(Action.RIGHT_CLICK_AIR, null, EquipmentSlot.HAND));
        hold(new ItemStack(Material.AIR));
        listener.onInteract(interact(Action.RIGHT_CLICK_AIR, null, EquipmentSlot.HAND));

        assertEquals(List.of(), inputs());
    }

    @Test
    void dealingDamageHandsOverTheHitAndWhoWasHit() {
        hold(wand);
        final Zombie zombie = server.getWorlds().getFirst().spawn(player.getLocation(), Zombie.class);
        final DamageEvent hit = new DamageEvent(zombie, player, player, mock(DamageSource.class),
                cause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4);

        listener.onDamageDealt(hit);
        listener.onDamageTaken(hit);

        assertEquals(List.of(InteractionInputs.DAMAGE_DEALT), inputs(), "the zombie holds nothing");
        final InteractionContext context = setUpWith(0);
        verify(context).set(InputMeta.DAMAGE_EVENT, hit);
        verify(context).set(InputMeta.TARGET, zombie);
        verify(context).set(InputMeta.DAMAGER, player);
    }

    @Test
    void takingDamageHandsOverWhoDidIt() {
        hold(wand);
        final Zombie zombie = server.getWorlds().getFirst().spawn(player.getLocation(), Zombie.class);
        final DamageEvent hit = new DamageEvent(player, zombie, zombie, mock(DamageSource.class),
                cause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4);

        listener.onDamageTaken(hit);
        listener.onDamageDealt(new DamageEvent(player, null, null, mock(DamageSource.class),
                cause(EntityDamageEvent.DamageCause.FALL), 2));

        assertEquals(List.of(InteractionInputs.DAMAGE_TAKEN), inputs(), "a fall has no damager");
        final InteractionContext context = setUpWith(0);
        verify(context).set(InputMeta.TARGET, player);
        verify(context).set(InputMeta.DAMAGER, zombie);
    }

    @Test
    void breakingKillingSneakingJumpingAndThrowingEachHaveTheirOwnInput() {
        hold(wand);
        final Block stone = block(Material.STONE);
        final BlockBreakEvent broken = new BlockBreakEvent(stone, player);
        listener.onBlockBreak(broken);
        final LivingEntity victim = mock(LivingEntity.class);
        when(victim.getKiller()).thenReturn(player);
        listener.onKill(new EntityDeathEvent(victim, mock(DamageSource.class), List.of()));
        listener.onSneakToggle(new PlayerToggleSneakEvent(player, true));
        listener.onSneakToggle(new PlayerToggleSneakEvent(player, false));
        listener.onEntityJump(new EntityJumpEvent(player));
        listener.onPlayerJump(new PlayerJumpEvent(player, player.getLocation(), player.getLocation()));
        final Trident trident = mock(Trident.class);
        when(trident.getShooter()).thenReturn(player);
        when(trident.getItemStack()).thenReturn(wand);
        final ProjectileLaunchEvent thrown = new ProjectileLaunchEvent(trident);
        listener.onThrow(thrown);

        assertEquals(List.of(InteractionInputs.BLOCK_BREAK, InteractionInputs.KILL, InteractionInputs.SNEAK_START,
                InteractionInputs.SNEAK_END, InteractionInputs.JUMP, InteractionInputs.JUMP, InteractionInputs.THROW),
                inputs());
        assertTrue(thrown.isCancelled(), "the trident stays in hand");
        verify(setUpWith(0)).set(InputMeta.BROKEN_BLOCK, stone);
        verify(setUpWith(1)).set(InputMeta.KILLED_ENTITY, victim);
        verify(setUpWith(2)).set(InputMeta.IS_SNEAKING, true);
    }

    @Test
    void passiveTriggersNeedAnItemWithInteractions() {
        hold(new ItemStack(Material.STICK));
        final LivingEntity victim = mock(LivingEntity.class);
        listener.onKill(new EntityDeathEvent(victim, mock(DamageSource.class), List.of()));
        when(victim.getKiller()).thenReturn(player);
        listener.onKill(new EntityDeathEvent(victim, mock(DamageSource.class), List.of()));
        listener.onBlockBreak(new BlockBreakEvent(block(Material.STONE), player));
        listener.onSneakToggle(new PlayerToggleSneakEvent(player, true));
        listener.onPlayerJump(new PlayerJumpEvent(player, player.getLocation(), player.getLocation()));
        listener.onEntityJump(new EntityJumpEvent(player));
        listener.onDamageTaken(new DamageEvent(mock(Arrow.class), player, player,
                mock(DamageSource.class), cause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 1));
        final Trident trident = mock(Trident.class);
        when(trident.getShooter()).thenReturn(player);
        when(trident.getItemStack()).thenReturn(new ItemStack(Material.TRIDENT));
        listener.onThrow(new ProjectileLaunchEvent(trident));
        listener.onThrow(new ProjectileLaunchEvent(mock(Arrow.class)));

        assertEquals(List.of(), inputs());
    }

    @Test
    void leftAndRightClicksInAnInventoryAreInputsButOtherClicksAreNot() {
        final InventoryClickEvent left = inventoryClick(ClickType.LEFT, wand);
        listener.onInventoryClick(left);
        listener.onInventoryClick(inventoryClick(ClickType.SHIFT_RIGHT, wand));
        listener.onInventoryClick(inventoryClick(ClickType.MIDDLE, wand));
        listener.onInventoryClick(inventoryClick(ClickType.LEFT, new ItemStack(Material.STICK)));
        listener.onInventoryClick(inventoryClick(ClickType.LEFT, null));

        assertEquals(List.of(InteractionInputs.INVENTORY_LEFT_CLICK, InteractionInputs.INVENTORY_RIGHT_CLICK), inputs());
        assertTrue(left.isCancelled());
    }

    @Test
    void theSwapKeyIsAnInputWhenHoldingAnItemWithInteractions() {
        final Client client = mock(Client.class, RETURNS_DEEP_STUBS);
        when(client.getGamer().getPlayer()).thenReturn(player);
        listener.onGamerJoin(new ClientJoinEvent(client, player));
        verify(client.getGamer()).setOffhandExecutor(eq(0), any());

        assertFalse(listener.onSwapHand(client, null), "empty hand");
        hold(new ItemStack(Material.STICK));
        assertFalse(listener.onSwapHand(client, null), "nothing to run");
        hold(wand);
        assertTrue(listener.onSwapHand(client, null));

        assertEquals(List.of(InteractionInputs.SWAP_HAND), inputs());
    }

    @Test
    void theHeldItemIsTrackedThroughJoinsSwapsAndSlotChanges() {
        hold(wand);
        listener.onJoin(new PlayerJoinEvent(player, Component.empty()));
        final int held = player.getInventory().getHeldItemSlot();
        final ItemStack stick = new ItemStack(Material.STICK);
        listener.onSlotChange(slotChange(held, stick));
        listener.onSlotChange(slotChange(held + 1, new ItemStack(Material.DIRT)));
        final EntityEquipmentChangedEvent.EquipmentChange change = mock(EntityEquipmentChangedEvent.EquipmentChange.class);
        final ItemStack bow = new ItemStack(Material.BOW);
        when(change.newItem()).thenReturn(bow);
        listener.onHeld(new EntityEquipmentChangedEvent(player, Map.of(EquipmentSlot.HAND, change)));
        listener.onHeld(new EntityEquipmentChangedEvent(player, Map.of(EquipmentSlot.HEAD, change)));

        verify(holds).updateHeldItem(player, wand);
        verify(holds).updateHeldItem(player, stick);
        verify(holds).updateHeldItem(player, bow);
        verify(holds, never()).updateHeldItem(player, new ItemStack(Material.DIRT));
    }

    @Test
    void leavingForgetsThePlayerEverywhere() {
        listener.onPlayerQuit(new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));

        verify(holds).removeActor(player.getUniqueId());
        verify(states).removeActor(player.getUniqueId());
        verify(active).removeActor(player.getUniqueId());
    }

    private static VanillaDamageCause cause(EntityDamageEvent.DamageCause cause) {
        return new VanillaDamageCause(cause, TriState.NOT_SET);
    }

    /** Mocked, because building the real event asks MockBukkit's inventory view to convert the slot. */
    private PlayerInventorySlotChangeEvent slotChange(int slot, ItemStack now) {
        final PlayerInventorySlotChangeEvent event = mock(PlayerInventorySlotChangeEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getSlot()).thenReturn(slot);
        when(event.getNewItemStack()).thenReturn(now);
        return event;
    }

    private void hold(ItemStack stack) {
        player.getInventory().setItemInMainHand(stack);
    }

    private Block block(Material type) {
        final Block block = player.getWorld().getBlockAt(0, 10, 0);
        block.setType(type);
        return block;
    }

    private PlayerInteractEvent interact(Action action, @Nullable Block block, EquipmentSlot hand) {
        return new PlayerInteractEvent(player, action, player.getInventory().getItemInMainHand(), block,
                BlockFace.UP, hand);
    }

    private InventoryClickEvent inventoryClick(ClickType click, @Nullable ItemStack clicked) {
        final InventoryView view = mock(InventoryView.class);
        when(view.getPlayer()).thenReturn(player);
        when(view.getBottomInventory()).thenReturn(player.getInventory());
        when(view.getTopInventory()).thenReturn(player.getInventory());
        when(view.getItem(0)).thenReturn(clicked);
        when(view.convertSlot(0)).thenReturn(0);
        return new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, 0, click, InventoryAction.PICKUP_ALL);
    }

    /** Every input the executor was asked to run, in order. */
    private List<InteractionInput> inputs() {
        final ArgumentCaptor<InteractionInput> inputs = ArgumentCaptor.forClass(InteractionInput.class);
        verify(executor, atLeast(0)).processInput(any(), inputs.capture(), any(InteractionChain.class), any(), any(), any(),
                any());
        return inputs.getAllValues();
    }

    /** Runs the data set-up handed over with the {@code index}th input against a context that records it. */
    @SuppressWarnings("unchecked")
    private InteractionContext setUpWith(int index) {
        final ArgumentCaptor<Consumer<InteractionContext>> setUps = ArgumentCaptor.forClass(Consumer.class);
        verify(executor, atLeast(1)).processInput(any(), any(), any(InteractionChain.class), any(), any(), any(),
                setUps.capture());
        final InteractionContext context = mock(InteractionContext.class);
        setUps.getAllValues().get(index).accept(context);
        return context;
    }

    private static final class Noop extends AbstractInteraction {

        private Noop() {
            super("noop");
        }

        @Override
        protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                        @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            return InteractionResult.Success.ADVANCE;
        }
    }
}
