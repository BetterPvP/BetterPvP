package me.mykindos.betterpvp.core.interaction.listener;

import com.destroystokyo.paper.event.entity.EntityJumpEvent;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.context.InteractionItemContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.source.ActorChainRegistry;
import me.mykindos.betterpvp.core.interaction.source.InteractionDispatcher;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.interaction.tracker.HoldTracker;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Listener that captures inputs and routes them to the interaction system.
 * Delegates routing to {@link InteractionDispatcher}, which offers each input to the held item's chain and the
 * actor's own chains,
 * running interactions to {@link ActiveInteractionTracker},
 * and hold management to {@link HoldTracker}.
 */
@CustomLog
@Singleton
public class InteractionListener implements Listener, PacketListener {

    private static final long ATTACK_COOLDOWN_MS = 50; // Rate limit attack packets (~20/sec max)

    private final ItemFactory itemFactory;
    private final SmartBlockFactory smartBlockFactory;
    private final InteractionStateManager stateManager;
    private final InteractionDispatcher dispatcher;
    private final ActorChainRegistry actorChains;
    private final ActiveInteractionTracker activeInteractionTracker;
    private final HoldTracker holdTracker;
    private final Map<UUID, Long> lastAttackTime = new ConcurrentHashMap<>();

    @Inject
    InteractionListener(ItemFactory itemFactory, SmartBlockFactory smartBlockFactory,
                        InteractionStateManager stateManager, InteractionDispatcher dispatcher,
                        ActorChainRegistry actorChains, ActiveInteractionTracker activeInteractionTracker,
                        HoldTracker holdTracker) {
        this.itemFactory = itemFactory;
        this.smartBlockFactory = smartBlockFactory;
        this.stateManager = stateManager;
        this.dispatcher = dispatcher;
        this.actorChains = actorChains;
        this.activeInteractionTracker = activeInteractionTracker;
        this.holdTracker = holdTracker;
        PacketEvents.getAPI().getEventManager().registerListener(this, PacketListenerPriority.LOW);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        final PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Client.INTERACT_ENTITY) {
            onLeftClickEntity(event);
        }
    }

    // MARK: Click Handlers

    /**
     * Handle left-click on entity via packet.
     * We do this here and not DamageEvent because we want it to stop happening altogether.
     * Additionally, if the resulting execution ALSO damages using our own damage system
     * then listening to this in a DamageEvent would cause a stack overflow.
     */
    public void onLeftClickEntity(PacketReceiveEvent event) {
        final Player damager = event.getPlayer();
        final WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
        if (packet.getAction() != WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
            return; // only care for attacks
        }

        // Rate limit attack packets to prevent spam
        long now = System.currentTimeMillis();
        Long lastAttack = lastAttackTime.get(damager.getUniqueId());
        if (lastAttack != null && (now - lastAttack) < ATTACK_COOLDOWN_MS) {
            return;
        }
        lastAttackTime.put(damager.getUniqueId(), now);

        final Entity damagee = SpigotConversionUtil.getEntityById(damager.getWorld(), packet.getEntityId());
        if (damagee == null) {
            return; // invalid packet, will be handled by PlayerInteractEvent
        }

        ItemStack itemStack = damager.getEquipment().getItemInMainHand();
        InteractionInput input = damager.isSneaking() ? InteractionInputs.SHIFT_LEFT_CLICK : InteractionInputs.LEFT_CLICK;

        // Set up execution data callback for TARGET
        Consumer<InteractionContext> dataSetup = damagee instanceof LivingEntity living
                ? c -> c.set(InputMeta.TARGET, living)
                : null;

        final Core plugin = JavaPlugin.getPlugin(Core.class);
        if (InteractionItemContext.from(itemStack, itemFactory).isEmpty()) {
            if (actorChains.isEmpty()) {
                return;
            }
            // Only the actor's own chains can take this click. Run them on the main thread without holding up the
            // packet, so an ordinary hit is never delayed or cancelled by them.
            Bukkit.getScheduler().runTask(plugin, () -> dispatcher.dispatch(damager, input, itemStack, dataSetup));
            return;
        }

        // We have to stall this thread to wait for the dispatch
        // It doesn't matter if we stall, because we otherwise would be running
        // it on this thread anyway, which would be blocking too.
        CompletableFuture.runAsync(() -> {
            if (dispatcher.dispatch(damager, input, itemStack, dataSetup)) {
                event.setCancelled(true);
            }
        }, Bukkit.getScheduler().getMainThreadExecutor(plugin))
                .orTimeout(100, TimeUnit.MILLISECONDS)
                .exceptionally(e -> {
                    log.error("Error processing interaction input", e).submit();
                    return null;
                })
                .join();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY) {
            return;
        }

        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        ItemStack itemStack = event.getPlayer().getEquipment().getItem(event.getHand());
        if (itemStack.getType().isAir() && actorChains.isEmpty()) {
            return;
        }

        Block block = event.getClickedBlock();
        if (block != null && (BlockKinds.isInteractable(block) || smartBlockFactory.isSmartBlock(block))) {
            return;
        }

        Player player = event.getPlayer();

        InteractionInput input = switch (event.getAction()) {
            case LEFT_CLICK_AIR, LEFT_CLICK_BLOCK ->
                    player.isSneaking() ? InteractionInputs.SHIFT_LEFT_CLICK : InteractionInputs.LEFT_CLICK;
            case RIGHT_CLICK_AIR, RIGHT_CLICK_BLOCK ->
                    player.isSneaking() ? InteractionInputs.SHIFT_RIGHT_CLICK : InteractionInputs.RIGHT_CLICK;
            default -> null;
        };

        final Consumer<InteractionContext> dataSetup = block == null ? null : c -> c.set(InputMeta.CLICKED_BLOCK, block);
        if (input != null && dispatcher.dispatch(player, input, itemStack, dataSetup)) {
            if (keepsBlockPose(event.getAction(), Objects.requireNonNullElse(event.getItem(), itemStack))) {
                // Only the block is denied. Denying the item use too would make Paper stop the use and resync the
                // inventory, so a sword held up through a channel drops and rises again on every repeated click.
                event.setUseInteractedBlock(Event.Result.DENY);
            } else {
                event.setCancelled(true);
            }
        }
    }

    /**
     * @return whether a right click an interaction took should still raise the held item: its use is only the
     * cosmetic block pose (a {@link DataComponentTypes#CONSUMABLE} with the {@link ItemUseAnimation#BLOCK}
     * animation, as weapon swords have), which never consumes the item and which channels read as the click being
     * held ({@code isHandRaised})
     */
    static boolean keepsBlockPose(@NotNull Action action, @NotNull ItemStack itemStack) {
        if (!action.isRightClick() || itemStack.getType().isAir()) {
            return false;
        }
        final Consumable consumable = itemStack.getData(DataComponentTypes.CONSUMABLE);
        return consumable != null && consumable.animation() == ItemUseAnimation.BLOCK;
    }

    // MARK: Hold Handlers (delegated to HoldTracker)

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHeld(EntityEquipmentChangedEvent event) {
        if (!event.getEquipmentChanges().containsKey(EquipmentSlot.HAND)) {
            return;
        }

        final LivingEntity entity = event.getEntity();
        ItemStack newItem = event.getEquipmentChanges().get(EquipmentSlot.HAND).newItem();
        holdTracker.updateHeldItem(entity, newItem);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSlotChange(PlayerInventorySlotChangeEvent event) {
        Player player = event.getPlayer();
        ItemStack newItem = event.getNewItemStack();
        if (event.getSlot() == player.getInventory().getHeldItemSlot()) {
            holdTracker.updateHeldItem(player, newItem);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        ItemStack itemInMainHand = player.getInventory().getItemInMainHand();
        holdTracker.updateHeldItem(player, itemInMainHand);
    }

    // MARK: Passive Trigger Handlers

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageDealt(DamageEvent event) {
        final LivingEntity damager = event.getDamager();
        if (damager == null) {
            return;
        }

        ItemStack mainHand = mainHand(damager);

        // Set up execution data callback for damage info
        Consumer<InteractionContext> dataSetup = c -> {
            c.set(InputMeta.DAMAGE_EVENT, event);
            c.set(InputMeta.DAMAGE_AMOUNT, event.getDamage());
            c.set(InputMeta.FINAL_DAMAGE, event.getModifiedDamage());
            c.set(InputMeta.DAMAGER, damager);
            if (event.isDamageeLiving()) {
                c.set(InputMeta.TARGET, Objects.requireNonNull(event.getLivingDamagee()));
            }
        };

        dispatcher.dispatch(damager, InteractionInputs.DAMAGE_DEALT, mainHand, dataSetup);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageTaken(DamageEvent event) {
        if (!event.isDamageeLiving()) {
            return;
        }

        final LivingEntity damagee = event.getLivingDamagee();
        ItemStack mainHand = mainHand(damagee);

        // Set up execution data callback for damage taken info
        Consumer<InteractionContext> dataSetup = c -> {
            c.set(InputMeta.DAMAGE_EVENT, event);
            c.set(InputMeta.DAMAGE_AMOUNT, event.getDamage());
            c.set(InputMeta.FINAL_DAMAGE, event.getModifiedDamage());
            c.set(InputMeta.TARGET, damagee);
            if (event.getDamager() instanceof LivingEntity damager) {
                c.set(InputMeta.DAMAGER, damager);
            }
        };

        dispatcher.dispatch(damagee, InteractionInputs.DAMAGE_TAKEN, mainHand, dataSetup);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        ItemStack mainHand = mainHand(player);
        Block block = event.getBlock();

        // Pass the block and the event itself — interactions that handle BLOCK_BREAK
        // are responsible for cancelling the event if they want to control breaking.
        Consumer<InteractionContext> dataSetup = c -> {
            c.set(InputMeta.BROKEN_BLOCK, block);
            c.set(InputMeta.BLOCK_BREAK_EVENT, event);
        };

        dispatcher.dispatch(player, InteractionInputs.BLOCK_BREAK, mainHand, dataSetup);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }

        ItemStack mainHand = mainHand(killer);

        // Set up execution data callback for kill info
        Consumer<InteractionContext> dataSetup = c -> {
            c.set(InputMeta.KILLED_ENTITY, event.getEntity());
            c.set(InputMeta.KILLER, killer);
        };

        dispatcher.dispatch(killer, InteractionInputs.KILL, mainHand, dataSetup);
    }

    @EventHandler
    public void onGamerJoin(ClientJoinEvent event) {
        event.getClient().getGamer().setOffhandExecutor(0, this::onSwapHand);
    }

    public boolean onSwapHand(@NotNull Client client, @Nullable ItemInstance itemInstance) {
        Player player = Objects.requireNonNull(client.getGamer().getPlayer());
        ItemStack itemStack = player.getInventory().getItemInMainHand();
        if (itemStack.getType() == Material.AIR && actorChains.isEmpty()) {
            return false;
        }
        return dispatcher.dispatch(player, InteractionInputs.SWAP_HAND, itemStack, null);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSneakToggle(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        ItemStack mainHand = mainHand(player);
        InteractionInput input = event.isSneaking() ? InteractionInputs.SNEAK_START : InteractionInputs.SNEAK_END;

        // Set up execution data callback for sneak state
        Consumer<InteractionContext> dataSetup = c -> c.set(InputMeta.IS_SNEAKING, event.isSneaking());

        dispatcher.dispatch(player, input, mainHand, dataSetup);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityJump(EntityJumpEvent event) {
        final LivingEntity entity = event.getEntity();
        ItemStack mainHand = mainHand(entity);
        dispatcher.dispatch(entity, InteractionInputs.JUMP, mainHand, null);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerJump(PlayerJumpEvent event) {
        final Player player = event.getPlayer();
        ItemStack mainHand = mainHand(player);
        dispatcher.dispatch(player, InteractionInputs.JUMP, mainHand, null);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onThrow(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof Trident trident)) {
            return;
        }
        if (!(trident.getShooter() instanceof Player player)) {
            return;
        }

        // Only a trident with its own interactions is taken over, so the throw stays an item input
        ItemStack itemStack = trident.getItemStack();
        if (InteractionItemContext.from(itemStack, itemFactory).isEmpty()) {
            return;
        }

        dispatcher.dispatch(player, InteractionInputs.THROW, itemStack, null);
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.SHIFT_LEFT && event.getClick() != ClickType.RIGHT && event.getClick() != ClickType.SHIFT_RIGHT) return;

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir()) return;

        // A click on an item in a menu belongs to that item, not to whoever clicked it
        if (InteractionItemContext.from(clicked, itemFactory).isEmpty()) return;

        InteractionInput input = (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.SHIFT_LEFT)
                ? InteractionInputs.INVENTORY_LEFT_CLICK : InteractionInputs.INVENTORY_RIGHT_CLICK;

        if (dispatcher.dispatch(player, input, clicked, null)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        holdTracker.removeActor(playerId);
        stateManager.removeActor(playerId);
        activeInteractionTracker.removeActor(playerId);
        actorChains.forget(playerId);
        lastAttackTime.remove(playerId);
    }

    private static @NotNull ItemStack mainHand(@NotNull LivingEntity entity) {
        final EntityEquipment equipment = entity.getEquipment();
        return equipment == null ? ItemStack.empty() : equipment.getItemInMainHand();
    }
}
