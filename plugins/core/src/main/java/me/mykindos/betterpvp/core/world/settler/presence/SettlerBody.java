package me.mykindos.betterpvp.core.world.settler.presence;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import org.bukkit.entity.Mob;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ThreadLocalRandom;

/**
 * What a settler's moves steer: one spawned mob and the clip that its model plays. A settler has another one each time it
 * spawns, because Golem ends the moves of a mob only after that is gone.
 */
@RequiredArgsConstructor
final class SettlerBody {

    /** Seconds that clips fade in and out. */
    private static final double BLEND = 0.2;

    @Getter private final Mob mob;
    @Nullable private ShownModel model;
    @Nullable private SettlerLook look;
    /** Null without tools. */
    @Nullable private ToolHand hand;
    /** The one that plays now, or null without a model. */
    @Nullable private String clip;

    /** Stands with the look's idle clip in its model, whose own clips for standing and walking would play along. */
    void dress(@NotNull ShownModel model, @NotNull SettlerLook look, @Nullable ToolHand hand) {
        this.model = model;
        this.look = look;
        this.hand = hand;
        model.setAct(Act.IDLE, null);
        model.setAct(Act.WALK, null);
        play(look.getIdleAnimation());
    }

    /** Stops what it does and puts its tool away. */
    void stand() {
        stopWalking();
        if (hand != null) {
            hand.putAway();
        }
        if (look != null) {
            play(look.getIdleAnimation());
        }
    }

    void stopWalking() {
        mob.getPathfinder().stopPathfinding();
    }

    void playWalk() {
        if (look != null) {
            play(look.getWalkAnimation());
        }
    }

    /** Pulls out one of its tools and works with that. */
    void playWork() {
        if (hand != null) {
            play(hand.pullOut().getWorkAnimation());
        } else if (look != null) {
            play(look.getWorkAnimation());
        }
    }

    /** Whether it has another tool to work with. */
    boolean canSwitchTools() {
        return hand != null && hand.hasSeveral();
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
    static long randomRest() {
        return ThreadLocalRandom.current().nextLong(5_000, 15_001);
    }
}
