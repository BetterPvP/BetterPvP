package me.mykindos.betterpvp.core.world.settler.presence;

import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.State;
import lombok.Getter;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;

import static dev.brauw.golem.api.mob.Moves.move;
import static dev.brauw.golem.api.mob.Parts.moves;

/**
 * The body of one settler, a mob of Golem that gets its moves here each time it spawns. It works at its post while it has
 * one and otherwise wanders around its home, resting between trips, and faces a player close by while it stands.
 */
public class SettlerNPC extends ModeledNPC {

    /** While a player is close enough for the server to tick the body. */
    static final State WATCHED = State.named("watched");

    /**
     * The server ticks animals only this close to a player. Further out a body stops mid-step, so it has to stand before
     * that.
     */
    private static final double ENTITY_ACTIVATION_RANGE = 32;

    @Getter private final UUID settlerId;
    private final SettlerFactory settlers;
    private final Function<Location, List<Location>> wayToWork;
    private final LongSupplier clock;

    private SettlerBody body;
    private Attending attending;
    private Gathering gathering;
    private Working working;

    SettlerNPC(@NotNull SettlerFactory factory, @NotNull UUID settlerId,
               @NotNull Function<Location, List<Location>> wayToWork, @NotNull LongSupplier clock) {
        super(factory);
        this.settlers = factory;
        this.settlerId = settlerId;
        this.wayToWork = wayToWork;
        this.clock = clock;
    }

    @Override
    protected void onInit() {
        final org.bukkit.entity.Mob entity = (org.bukkit.entity.Mob) getEntity();
        body = new SettlerBody(entity);
        attending = new Attending(clock);
        gathering = new Gathering(body, clock, new Glance(entity));
        working = new Working(body, wayToWork, clock);
        final Wandering wandering = new Wandering(body, clock, new Glance(entity));

        final Mob mob = settlers.mob(entity);
        mob.addPart(() -> watching -> {
            watch(watching);
            watching.every(Duration.ofSeconds(1), () -> watch(watching));
        });
        mob.addPart(moves(
                move(() -> attending).when(WATCHED),
                move(() -> gathering).when(WATCHED),
                move(() -> working).when(WATCHED),
                move(() -> wandering).when(WATCHED)));
    }

    private void watch(Mob mob) {
        final Location at = mob.getEntity().getLocation();
        if (!at.getWorld().getNearbyPlayers(at, ENTITY_ACTIVATION_RANGE).isEmpty()) {
            mob.become(WATCHED);
        } else if (mob.is(WATCHED)) {
            mob.leave(WATCHED);
            // The server may have stopped ticking the body already, and then its moves don't end until somebody is back
            body.stand();
            working.replan();
        }
    }

    /** Stops, faces {@code player} for a moment, then goes on. Does nothing before the settler has spawned. */
    void attend(@NotNull Player player) {
        if (attending != null) {
            attending.attend(player);
        }
    }

    /** Goes to a random point near {@code spot}, rests there, then goes on. Does nothing before the settler has spawned. */
    void gather(@NotNull Location spot) {
        if (gathering != null) {
            gathering.gather(spot);
        }
    }

    /** Decides anew whether it has a post and how to get there. */
    void replan() {
        working.replan();
    }

    /** Puts its body in the look's clips. {@code hand} is null without tools. */
    void dress(@NotNull ShownModel model, @NotNull SettlerLook look, @Nullable ToolHand hand) {
        body.dress(model, look, hand);
    }
}
