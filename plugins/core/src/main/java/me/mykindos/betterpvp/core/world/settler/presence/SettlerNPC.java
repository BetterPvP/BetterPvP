package me.mykindos.betterpvp.core.world.settler.presence;

import lombok.Getter;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.mob.Disposition;
import me.mykindos.betterpvp.core.scene.mob.SceneMob;
import me.mykindos.betterpvp.core.scene.mob.ai.component.LookAtNearbyPlayerComponent;
import me.mykindos.betterpvp.core.scene.mob.ai.component.PostComponent;
import me.mykindos.betterpvp.core.scene.mob.ai.component.WanderComponent;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Function;

/**
 * The body of one settler. It works at its post while it has one and otherwise wanders around its home, resting
 * between trips, and faces a player close by while it stands.
 */
public class SettlerNPC extends SceneMob {

    /**
     * The server ticks animals only this close to a player. Further out a body stops mid-step, so the AI has to stop
     * with it.
     */
    private static final double ENTITY_ACTIVATION_RANGE = 32;

    @Getter private final UUID settlerId;
    private final Function<Location, List<Location>> wayToWork;
    private final LongSupplier clock;

    SettlerNPC(@NotNull SceneObjectFactory factory, @NotNull UUID settlerId,
               @NotNull Function<Location, List<Location>> wayToWork, @NotNull LongSupplier clock) {
        super(factory, EntityType.PIG, Disposition.NEUTRAL, clock);
        this.settlerId = settlerId;
        this.wayToWork = wayToWork;
        this.clock = clock;
        setOrderSpeed(0.6);
        setActivationRadius(ENTITY_ACTIVATION_RANGE);
    }

    @Override
    protected void registerComponents() {
        getAi().add(new PostComponent(this, () -> wayToWork.apply(getEntity().getLocation()), clock).speed(0.8));
        getAi().add(new WanderComponent(this, clock).wanderRadius(12).wanderSpeed(0.6)
                .rest(5_000, 15_000).checkFloor(2));
        getAi().add(new LookAtNearbyPlayerComponent(this).radius(5));
    }
}
