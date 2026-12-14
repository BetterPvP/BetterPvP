package me.mykindos.betterpvp.core.combat.throwables;

import lombok.Data;
import lombok.Setter;
import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@Data
public class ThrowableItem {

    private final ThrowableListener listener;
    private final List<LivingEntity> immunes = new ArrayList<>();
    private final Item item;
    private final LivingEntity thrower;
    private final String name;
    private final long expireTime;
    private final long creationTime;

    private boolean collideGround;
    /**
     * Whether flying into a block, on any face, stops the item where it struck and counts as hitting the ground
     * there. Without it an item only lands once it rests on top of a block, after it has slid down or bounced off
     * any wall it met.
     */
    private boolean stopAtBlocks;
    /** Whether it has stopped against a block ({@link #stopAtBlocks}). */
    private boolean stopped;
    private boolean removeOnCollision;
    private boolean singleCollision;
    private double collisionRadius = 0.4;
    private boolean removeInWater;

    private Location lastLocation;
    /**
     * Its velocity at the last check, with {@link #lastLocation}: the flight it was on, which a block it has since
     * flown into cuts short. Null until first recorded.
     */
    private @Nullable Vector lastVelocity;

    @Setter
    private boolean canHitFriendlies;

    public ThrowableItem(ThrowableListener listener, Item item, LivingEntity thrower, String name, long expireTime) {
        this(listener, item, thrower, name, expireTime, false);
    }

    public ThrowableItem(ThrowableListener listener, Item item, LivingEntity thrower, String name, long expireTime, boolean removeOnCollision) {
        this.listener = listener;
        this.item = item;
        this.thrower = thrower;
        this.name = name;
        this.expireTime = System.currentTimeMillis() + expireTime;
        this.creationTime = System.currentTimeMillis();
        this.removeOnCollision = removeOnCollision;
        this.singleCollision = true;
        this.collideGround = false;
        this.canHitFriendlies = false;
        this.lastLocation = item.getLocation();
        item.setPickupDelay(Integer.MAX_VALUE);
    }

    public long getAge() {
        return System.currentTimeMillis() - this.creationTime;
    }
}