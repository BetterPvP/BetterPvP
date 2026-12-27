package me.mykindos.betterpvp.core.world.settler.presence;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.State;
import lombok.Getter;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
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
    /** Seconds that clips fade in and out. */
    private static final double BLEND = 0.2;

    @Getter private final UUID settlerId;
    private final SettlerFactory settlers;
    private final Function<Location, List<Location>> wayToWork;
    private final LongSupplier clock;

    private Attending attending;
    private Gathering gathering;
    private Working working;

    @Nullable private ShownModel model;
    @Nullable private SettlerLook look;
    /** The one that plays now, or null without a model. */
    @Nullable private String clip;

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
        model = null;
        look = null;
        clip = null;
        attending = new Attending(clock);
        gathering = new Gathering(this, clock, new Glance(getBody()));
        working = new Working(this, wayToWork, clock);
        final Wandering wandering = new Wandering(this, clock, new Glance(getBody()));

        final Mob mob = settlers.mob(getBody());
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
        final Location at = getBody().getLocation();
        if (!at.getWorld().getNearbyPlayers(at, ENTITY_ACTIVATION_RANGE).isEmpty()) {
            mob.become(WATCHED);
        } else if (mob.is(WATCHED)) {
            mob.leave(WATCHED);
            // The server may have stopped ticking the body already, and its moves with it
            stand();
        }
    }

    @NotNull org.bukkit.entity.Mob getBody() {
        return (org.bukkit.entity.Mob) getEntity();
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

    /** Stands with the look's idle clip in its model, whose own clips for standing and walking would play along. */
    void dress(@NotNull ShownModel model, @NotNull SettlerLook look) {
        this.model = model;
        this.look = look;
        model.setAct(Act.IDLE, null);
        model.setAct(Act.WALK, null);
        play(look.getIdleAnimation());
    }

    void stand() {
        stopWalking();
        if (look != null) {
            play(look.getIdleAnimation());
        }
    }

    void stopWalking() {
        getBody().getPathfinder().stopPathfinding();
    }

    void playWalk() {
        if (look != null) {
            play(look.getWalkAnimation());
        }
    }

    void playWork() {
        if (look != null) {
            play(look.getWorkAnimation());
        }
    }

    /** Clips that repeat would play on top of each other, so the one before has to stop. */
    private void play(@NotNull String next) {
        if (clip != null && !clip.equals(next)) {
            model.getAnimations().stop(Clips.name(clip));
        }
        clip = next;
        model.getAnimations().play(Clips.loop(next, BLEND));
    }

    /** In milliseconds, how long a settler stands around after a trip. */
    long randomRest() {
        return ThreadLocalRandom.current().nextLong(5_000, 15_001);
    }
}
