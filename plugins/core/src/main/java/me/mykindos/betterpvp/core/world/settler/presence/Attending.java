package me.mykindos.betterpvp.core.world.settler.presence;

import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobMove;
import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.LongSupplier;

/** Stands and faces a player for a moment. */
@RequiredArgsConstructor
final class Attending implements MobMove {

    private static final long DURATION_MILLIS = 4_000;

    private final LongSupplier clock;
    @Nullable private Player player;
    private long until;

    /** Attends to {@code player}, restarting the time if it already attends to someone. */
    void attend(@NotNull Player player) {
        this.player = player;
        this.until = clock.getAsLong() + DURATION_MILLIS;
    }

    @Override
    public boolean fits(Mob mob) {
        return player != null && clock.getAsLong() < until;
    }

    @Override
    public void tick(Mob mob) {
        if (player != null && player.getWorld().equals(mob.getEntity().getWorld())) {
            mob.getEntity().lookAt(player.getEyeLocation());
        }
    }

    @Override
    public void stop(Mob mob) {
        player = null;
    }
}
