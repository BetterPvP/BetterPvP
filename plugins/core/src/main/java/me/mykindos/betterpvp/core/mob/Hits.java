package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Action;
import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.State;

/**
 * How a mob hurts others, beyond what Golem's {@code hurt} says. While a mob is in one of these states, it goes for each
 * hit of the mob.
 */
public final class Hits {

    /** Its hits count in full, whatever the other wears. */
    public static final State IGNORE_ARMOUR = State.named("hits ignore armour");
    /** Whoever it hits can be hurt again right away. */
    public static final State LEAVE_NO_IMMUNITY = State.named("hits leave no immunity");
    /** Its hits don't knock back by themselves. A push that a hit has of its own stays. */
    public static final State WITHOUT_KNOCKBACK = State.named("hits without knockback");
    /** Whoever holds up a shield isn't hurt at all. */
    public static final State SPARE_BLOCKING = State.named("hits spare blocking");

    /** Its hits also reach whoever it can't see, such as with something that it threw. All others stop at a wall. */
    public static final State REACH_UNSEEN = State.named("hits reach whoever it can't see");

    private Hits() {
    }

    /** One hit that is like this, whatever the others of the mob are. A warning has to be on a hit of its own. */
    public static Action with(State how, Action hit) {
        return run -> {
            final Mob mob = run.getMob();
            if (mob.is(how)) {
                run.act(hit);
                return;
            }
            mob.become(how);
            try {
                run.act(hit);
            } finally {
                mob.leave(how);
            }
        };
    }
}
