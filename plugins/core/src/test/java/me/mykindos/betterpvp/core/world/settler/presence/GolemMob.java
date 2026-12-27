package me.mykindos.betterpvp.core.world.settler.presence;

import dev.brauw.golem.api.mob.Handle;
import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobMove;
import dev.brauw.golem.api.mob.MobMoveMaker;
import dev.brauw.golem.api.mob.MobPart;
import dev.brauw.golem.api.mob.MobPartMaker;
import dev.brauw.golem.api.mob.Move;
import dev.brauw.golem.api.mob.MovesPart;
import dev.brauw.golem.api.mob.State;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.bukkit.Location;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Stands in for a mob of Golem, of which only the interface is there in tests. It keeps states, runs what happens every
 * second when told to, and takes turns through its moves as Golem does: the first that is in its states and fits.
 */
final class GolemMob {

    @AllArgsConstructor
    private static final class Turn {

        private final Move settings;
        private final MobMove move;
    }

    @Getter private final Mob mob = mock(Mob.class);
    private final Set<State> states = new HashSet<>();
    private final List<Runnable> everySecond = new ArrayList<>();
    private List<Turn> turns = List.of();
    private Turn now;

    GolemMob(org.bukkit.entity.Mob body, Location home) {
        when(mob.getEntity()).thenReturn(body);
        when(mob.getHome()).thenReturn(home.clone());
        when(mob.is(any(State.class))).thenAnswer(invocation -> states.contains(invocation.<State>getArgument(0)));
        doAnswer(invocation -> states.add(invocation.getArgument(0))).when(mob).become(any(State.class));
        doAnswer(invocation -> states.remove(invocation.<State>getArgument(0))).when(mob).leave(any(State.class));
        when(mob.every(eq(Duration.ofSeconds(1)), any(Runnable.class))).thenAnswer(invocation -> {
            everySecond.add(invocation.getArgument(1));
            return mock(Handle.class);
        });
        when(mob.addPart(any(MobPartMaker.class))).thenAnswer(invocation -> {
            final MobPartMaker maker = invocation.getArgument(0);
            if (maker instanceof MovesPart moves) {
                turns = moves.getMoves().stream()
                        .map(move -> new Turn(move, ((MobMoveMaker) move.getKind()).make()))
                        .toList();
                return Optional.empty();
            }
            final MobPart part = maker.make();
            part.added(mob);
            return Optional.of(part);
        });
    }

    void second() {
        everySecond.forEach(Runnable::run);
    }

    void tick() {
        choose();
        if (now != null) {
            now.move.tick(mob);
        }
    }

    void end() {
        change(null);
    }

    private void choose() {
        if (now != null && !(isRight(now) && now.move.goesOn(mob))) {
            change(null);
        }
        for (Turn turn : turns) {
            if (turn == now) {
                return;
            }
            if (isRight(turn) && turn.move.fits(mob)) {
                change(turn);
                return;
            }
        }
    }

    private void change(Turn to) {
        if (now != null) {
            now.move.stop(mob);
            mob.getEntity().getPathfinder().stopPathfinding();
        }
        now = to;
        if (now != null) {
            now.move.start(mob);
        }
    }

    private boolean isRight(Turn turn) {
        return states.containsAll(turn.settings.getStates());
    }
}
