package me.mykindos.betterpvp.core.cooldowns;

import lombok.Builder;
import lombok.Value;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * How a cooldown should behave once {@link CooldownManager} starts it.
 */
@Value
@Builder
public class CooldownRequest {

    /** How long the cooldown lasts, in seconds. */
    double duration;

    /** Whether the player hears about it when refused, and when it recharges. */
    boolean inform;

    @Builder.Default
    boolean removeOnDeath = true;

    /** Whether the cooldown may be cancelled before it runs out. */
    boolean cancellable;

    /**
     * When the action bar shows the cooldown. With no condition the cooldown gets no action bar at all.
     */
    @Nullable Predicate<Gamer> actionBarCondition;

    @Builder.Default
    int actionBarPriority = 1000;

    /** Runs once when the cooldown runs out or is removed. */
    @Nullable Consumer<Cooldown> onExpire;
}
