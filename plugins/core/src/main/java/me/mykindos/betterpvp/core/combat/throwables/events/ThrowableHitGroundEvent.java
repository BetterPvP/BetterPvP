package me.mykindos.betterpvp.core.combat.throwables.events;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import org.bukkit.Location;

@EqualsAndHashCode(callSuper = true)
public class ThrowableHitGroundEvent extends ThrowableHitEvent {

    /** Where it hit the ground. */
    @Getter
    private final Location location;

    public ThrowableHitGroundEvent(ThrowableItem throwable, Location location) {
        super(throwable);
        this.location = location;
    }
}
