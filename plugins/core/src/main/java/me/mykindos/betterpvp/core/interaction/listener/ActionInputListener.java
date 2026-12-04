package me.mykindos.betterpvp.core.interaction.listener;

import com.destroystokyo.paper.event.player.PlayerReadyArrowEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.source.InteractionDispatcher;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Turns projectile, bow, drop, sprint and per-tick events into interaction inputs:
 * {@link InteractionInputs#PROJECTILE_LAUNCH}, {@link InteractionInputs#PROJECTILE_HIT},
 * {@link InteractionInputs#BOW_DRAW}, {@link InteractionInputs#BOW_SHOOT}, {@link InteractionInputs#DROP_ITEM},
 * {@link InteractionInputs#SPRINT_START} and {@link InteractionInputs#TICK}.
 * <p>
 * Like the inputs in {@link InteractionListener}, each one goes through {@link InteractionDispatcher} with the item that
 * caused it: the bow for bow inputs, the dropped item for drops, and the shooter's or player's main hand for the rest.
 * The dispatcher offers it to that item's chain and to the actor's own chains.
 */
@Singleton
public class ActionInputListener implements Listener {

    private final InteractionDispatcher dispatcher;

    /** Players whose next drop comes from an inventory screen rather than the drop key. */
    private final Set<UUID> inventoryDrops = ConcurrentHashMap.newKeySet();

    @Inject
    ActionInputListener(InteractionDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    // MARK: Projectiles

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        final Projectile projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof LivingEntity shooter)) {
            return;
        }

        processMainHand(shooter, InteractionInputs.PROJECTILE_LAUNCH, c -> {
            c.set(InputMeta.PROJECTILE, projectile);
            c.set(InputMeta.SHOOTER, shooter);
            c.set(InputMeta.PROJECTILE_LAUNCH_EVENT, event);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        final Projectile projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof LivingEntity shooter) || !shooter.isValid()) {
            return;
        }

        final Entity hitEntity = event.getHitEntity();
        final Block hitBlock = event.getHitBlock();
        final Location hitLocation = projectile.getLocation();
        processMainHand(shooter, InteractionInputs.PROJECTILE_HIT, c -> {
            c.set(InputMeta.PROJECTILE, projectile);
            c.set(InputMeta.SHOOTER, shooter);
            c.set(InputMeta.PROJECTILE_HIT_EVENT, event);
            c.set(InputMeta.PROJECTILE_HIT_LOCATION, hitLocation);
            if (hitEntity instanceof LivingEntity living) {
                c.set(InputMeta.PROJECTILE_HIT_ENTITY, living);
            }
            if (hitBlock != null) {
                c.set(InputMeta.PROJECTILE_HIT_BLOCK, hitBlock);
            }
        });
    }

    // MARK: Bows

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBowDraw(PlayerReadyArrowEvent event) {
        final ItemStack bow = event.getBow();
        final ItemStack arrow = event.getArrow();
        process(event.getPlayer(), bow, InteractionInputs.BOW_DRAW, c -> {
            c.set(InputMeta.BOW, bow);
            c.set(InputMeta.ARROW_ITEM, arrow);
        });
    }

    /**
     * Runs before MONITOR, so an interaction can still cancel the shot or swap its projectile.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBowShoot(EntityShootBowEvent event) {
        final LivingEntity shooter = event.getEntity();
        ItemStack bow = event.getBow();
        if (bow == null && shooter.getEquipment() != null) {
            bow = shooter.getEquipment().getItemInMainHand();
        }
        if (bow == null) {
            return;
        }

        final ItemStack usedBow = bow;
        final ItemStack arrow = event.getConsumable();
        process(shooter, usedBow, InteractionInputs.BOW_SHOOT, c -> {
            c.set(InputMeta.BOW, usedBow);
            c.set(InputMeta.BOW_FORCE, (double) event.getForce());
            c.set(InputMeta.BOW_SHOOT_EVENT, event);
            c.set(InputMeta.SHOOTER, shooter);
            if (event.getProjectile() instanceof Projectile projectile) {
                c.set(InputMeta.PROJECTILE, projectile);
            }
            if (arrow != null) {
                c.set(InputMeta.ARROW_ITEM, arrow);
            }
        });
    }

    // MARK: Drop & sprint

    /**
     * Drops from an inventory screen are not the drop key, so the drop that follows one is ignored.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrop(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player && event.getAction().name().contains("DROP")) {
            inventoryDrops.add(player.getUniqueId());
        }
    }

    /**
     * The drop is cancelled when an interaction ran, so the item stays in hand, as toggle skills expect.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        final Player player = event.getPlayer();
        if (inventoryDrops.remove(player.getUniqueId())) {
            return;
        }

        final ItemStack dropped = event.getItemDrop().getItemStack();
        if (process(player, dropped, InteractionInputs.DROP_ITEM,
                c -> c.set(InputMeta.DROPPED_ITEM, event.getItemDrop()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSprintStart(PlayerToggleSprintEvent event) {
        if (!event.isSprinting()) {
            return;
        }
        processMainHand(event.getPlayer(), InteractionInputs.SPRINT_START, null);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        inventoryDrops.remove(event.getPlayer().getUniqueId());
    }

    // MARK: Tick

    /**
     * Fires {@link InteractionInputs#TICK} once a tick, only for players whose held item's chain or own chains have a
     * node bound to it, so players without one cost a lookup and nothing more.
     */
    @UpdateEvent
    public void onTick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.isValid()) {
                continue;
            }

            // The dispatcher only offers a tick to chains that bind it
            dispatcher.dispatch(player, InteractionInputs.TICK, player.getInventory().getItemInMainHand(), null);
        }
    }

    private boolean processMainHand(@NotNull LivingEntity entity, @NotNull InteractionInput input,
                                    @Nullable Consumer<InteractionContext> executionDataSetup) {
        final EntityEquipment equipment = entity.getEquipment();
        final ItemStack mainHand = equipment == null ? null : equipment.getItemInMainHand();
        return dispatcher.dispatch(entity, input, mainHand, executionDataSetup);
    }

    private boolean process(@NotNull LivingEntity entity, @NotNull ItemStack itemStack, @NotNull InteractionInput input,
                            @Nullable Consumer<InteractionContext> executionDataSetup) {
        return dispatcher.dispatch(entity, input, itemStack, executionDataSetup);
    }
}
