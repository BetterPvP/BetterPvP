package me.mykindos.betterpvp.core.combat.throwables.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.events.ThrowableHitEntityEvent;
import me.mykindos.betterpvp.core.combat.throwables.events.ThrowableHitEvent;
import me.mykindos.betterpvp.core.combat.throwables.events.ThrowableHitGroundEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@Singleton
public class ThrowableItemListener implements Listener {

    /** Half the width of a dropped item's box, which is also the height of its centre above its feet. */
    public static final double ITEM_HALF_SIZE = 0.125;

    /** The squared speed below which a throwable counts as not moving. */
    private static final double MOVING = 1.0E-8;

    private final ThrowableHandler throwableHandler;
    private final BlockTrace blocks;

    @Inject
    ThrowableItemListener(ThrowableHandler throwableHandler) {
        this(throwableHandler, (start, direction, distance) -> start.getWorld()
                .rayTraceBlocks(start, direction, distance, FluidCollisionMode.NEVER, true));
    }

    /**
     * With {@code blocks} in place of the world's block ray trace, which tests can't run.
     */
    public ThrowableItemListener(ThrowableHandler throwableHandler, BlockTrace blocks) {
        this.throwableHandler = throwableHandler;
        this.blocks = blocks;
    }

    /** Finds the first block with a collision box along a line, or null if none. */
    @FunctionalInterface
    public interface BlockTrace {
        @Nullable RayTraceResult trace(@NotNull Location start, @NotNull Vector direction, double distance);
    }

    @UpdateEvent(delay = 125)
    public void removeThrowables() {
        throwableHandler.getThrowables().removeIf(throwable -> {
            if (throwable.getExpireTime() - System.currentTimeMillis() <= 0 || !throwable.getItem().isValid()) {
                throwable.getItem().remove();
                return true;
            }
            return false;
        });
    }

    @EventHandler
    public void onCollision(ThrowableHitEvent event) {
        if (event.isCancelled()) return;
        if (event.getThrowable().isRemoveOnCollision()) {
            event.getThrowable().getItem().remove();
        }
    }

    @UpdateEvent
    public void collisionCheck() {
        throwableHandler.getThrowables().forEach(throwable -> {
            if (throwable.getItem() != null && throwable.getItem().isValid()) {
                checkInWater(throwable);
                if (!checkBlockCollision(throwable)) {
                    checkGroundCollision(throwable);
                }
                checkEntityCollision(throwable);
                throwable.setLastLocation(throwable.getItem().getLocation());
                throwable.setLastVelocity(throwable.getItem().getVelocity());
                throwable.getListener().onTick(throwable);
            }
        });
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        throwableHandler.getThrowable(event.getItem()).ifPresent(throwable -> event.setCancelled(true));
    }

    @EventHandler(ignoreCancelled = true)
    public void onHopperPickup(InventoryPickupItemEvent event) {
        throwableHandler.getThrowable(event.getItem()).ifPresent(throwable -> event.setCancelled(true));
    }

    @EventHandler
    public void onMerge(ItemMergeEvent event) {
        throwableHandler.getThrowable(event.getEntity()).ifPresent(throwable -> event.setCancelled(true));
    }

    @EventHandler
    public void playerQuit(PlayerQuitEvent event) {
        throwableHandler.getThrowables().removeIf(throwableItem -> throwableItem.getThrower().equals(event.getPlayer()));
    }

    private void checkGroundCollision(ThrowableItem throwable) {
        if (!throwable.isCollideGround() || throwable.getItem() == null || !throwable.getItem().isValid()
                || !Footing.isGrounded(throwable.getItem())) {
            return;
        }

        throwableHandler.processThrowableHitGround(throwable, new ThrowableHitGroundEvent(throwable, throwable.getLastLocation()));
    }

    /**
     * For a throwable that {@link ThrowableItem#isStopAtBlocks() stops at blocks}: whether it struck a block's face
     * since the last check, or is about to this tick. If so the item stops there, held where it struck with no
     * gravity, and hits the ground at the point of contact.
     * <p>
     * An item meeting a wall has its speed into the wall zeroed by the server and drops down the wall (or bounces off
     * the floor), so waiting for it to rest on a block lands it somewhere it never struck. Two traces find the face,
     * side faces and ceilings included, whichever order this check and the server's move run in within a tick:
     * <ul>
     *     <li><b>behind</b>: along the velocity it had at the last check, from where it was then. Once the server has
     *     moved it into a wall its velocity no longer points at the wall, so only the flight it was on finds it;</li>
     *     <li><b>ahead</b>: along its velocity now, as far as it will fly this tick.</li>
     * </ul>
     *
     * @return whether it struck a block
     */
    public boolean checkBlockCollision(ThrowableItem throwable) {
        if (!throwable.isStopAtBlocks() || throwable.isStopped()) {
            return false;
        }
        final Item item = throwable.getItem();
        final Vector velocity = item.getVelocity();
        final Vector before = throwable.getLastVelocity();
        RayTraceResult hit = null;
        if (before != null && before.lengthSquared() > MOVING && throwable.getLastLocation() != null) {
            hit = trace(throwable.getLastLocation().clone().add(0, ITEM_HALF_SIZE, 0), before);
        }
        if (hit == null && velocity.lengthSquared() > MOVING) {
            hit = trace(item.getLocation().add(0, ITEM_HALF_SIZE, 0), velocity);
        }
        if (hit == null) {
            return false;
        }

        final Location contact = hit.getHitPosition().toLocation(item.getWorld());
        final BlockFace face = hit.getHitBlockFace();
        final Vector out = face == null ? new Vector() : face.getDirection().multiply(ITEM_HALF_SIZE);
        // Rest the item's box against the face it struck: its feet are half its size below its centre
        final Location rest = contact.clone().add(out).subtract(0, ITEM_HALF_SIZE, 0);
        throwable.setStopped(true);
        item.setGravity(false);
        item.setVelocity(new Vector());
        item.teleport(rest);
        throwable.setLastLocation(rest);
        throwableHandler.processThrowableHitGround(throwable, new ThrowableHitGroundEvent(throwable, contact));
        return true;
    }

    /** @return the block face struck flying one tick at {@code velocity} from {@code centre}, or null */
    private @Nullable RayTraceResult trace(Location centre, Vector velocity) {
        final double speed = velocity.length();
        final RayTraceResult hit = blocks.trace(centre, velocity.clone().multiply(1 / speed), speed + ITEM_HALF_SIZE);
        return hit == null || hit.getHitBlock() == null ? null : hit;
    }

    private void checkEntityCollision(ThrowableItem throwable) {
        if (throwable.getItem() == null || !throwable.getItem().isValid()) return;
        final Location location = throwable.getItem().getLocation().clone();
        final Location lastLocation = throwable.getLastLocation().clone();
        final double size = throwable.getCollisionRadius();

        // Attempt collision by nearby entities
        final List<LivingEntity> targets = UtilEntity.getNearbyEnemies(throwable.getThrower(), location, size);
        for (LivingEntity entity : targets) {
            if (throwable.getImmunes().contains(entity)) continue;
            throwableHandler.processThrowableHitEntity(throwable, new ThrowableHitEntityEvent(throwable, entity));
            if (throwable.isSingleCollision()) {
                break;
            }
        }

        if (!targets.isEmpty()) {
            return; // We hit an entity, so we don't need to fall back to ray trace
        }

        // Ray trace if all else fails
        UtilEntity.interpolateCollision(lastLocation, location, (float) size, entity -> {
            if (!(entity instanceof LivingEntity living) || living.equals(throwable.getThrower())) {
                return false;
            }

            return !throwable.getImmunes().contains(living);
        }).map(RayTraceResult::getHitEntity).map(LivingEntity.class::cast).ifPresent(entity -> {
            throwableHandler.processThrowableHitEntity(throwable, new ThrowableHitEntityEvent(throwable, entity));
        });
    }

    private void checkInWater(ThrowableItem item) {
        if (item.isRemoveInWater()) {
            if (BlockKinds.isWater(item.getItem().getLocation().getBlock())) {
                item.getItem().remove();
            }
        }
    }
}
